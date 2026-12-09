package br.ufpi.multaja.notificacoes;

import br.ufpi.multaja.notificacoes.client.UnidadeDTO;
import br.ufpi.multaja.notificacoes.client.UnidadesClient;
import br.ufpi.multaja.notificacoes.exception.RecursoNaoEncontradoException;
import br.ufpi.multaja.notificacoes.exception.ServicoIndisponivelException;
import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.TipoInfracao;
import br.ufpi.multaja.notificacoes.repository.ContestacaoRepository;
import br.ufpi.multaja.notificacoes.repository.NotificacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Casos do checklist do README (seção 8) para o notificacoes-service. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificacoesApiTests {

    static final long MARIA = 2L;
    static final long JOAO = 3L;

    @Autowired
    MockMvc mvc;

    @Autowired
    NotificacaoRepository notificacoes;

    @Autowired
    ContestacaoRepository contestacoes;

    /** Mesmo relógio do serviço (fuso de Brasília): as datas do teste não dependem do fuso da máquina. */
    @Autowired
    Clock relogio;

    /** O unidades-service é simulado: os testes não dependem dele estar no ar. */
    @MockitoBean
    UnidadesClient unidadesClient;

    @BeforeEach
    void limparBanco() {
        contestacoes.deleteAllInBatch();
        notificacoes.deleteAllInBatch();
    }

    // ---------------------------------------------------------------- auxiliares

    Notificacao criarNotificacao(long unidadeId, long proprietarioId, LocalDateTime dataRegistro) {
        return notificacoes.save(new Notificacao(unidadeId, "Unidade " + unidadeId, proprietarioId,
                TipoInfracao.BARULHO, "Barulho", dataRegistro.toLocalDate(), dataRegistro));
    }

    Notificacao criarNotificacaoRecente(long unidadeId, long proprietarioId) {
        return criarNotificacao(unidadeId, proprietarioId, LocalDateTime.now(relogio).minusHours(1));
    }

    ResultActions contestar(long notificacaoId, long usuarioId, String texto) throws Exception {
        return mvc.perform(post("/proprietario/notificacoes/{id}/contestacao", notificacaoId)
                .header("X-User-Id", usuarioId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":\"" + texto + "\"}"));
    }

    ResultActions responder(long notificacaoId, String acao, String json) throws Exception {
        return mvc.perform(post("/admin/notificacoes/{id}/contestacao/{acao}", notificacaoId, acao)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    ResultActions registrar(String json) throws Exception {
        return mvc.perform(post("/admin/notificacoes").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    static String novaNotificacao(long unidadeId, LocalDate data) {
        return """
                {"unidadeId": %d, "tipoInfracao": "BARULHO", "descricao": "Som alto", "dataOcorrencia": "%s"}
                """.formatted(unidadeId, data);
    }

    // ---------------------------------------------------------------- administrador

    @Nested
    class Administrador {

        @Test
        void registrarCopiaProprietarioDaUnidadeEFicaPendente() throws Exception {
            when(unidadesClient.buscarPorId(1L)).thenReturn(new UnidadeDTO(1L, "Bloco A - 101", MARIA));

            registrar(novaNotificacao(1, LocalDate.now(relogio)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("PENDENTE"))
                    .andExpect(jsonPath("$.proprietarioId").value(MARIA))
                    .andExpect(jsonPath("$.identificacaoUnidade").value("Bloco A - 101"))
                    .andExpect(jsonPath("$.podeContestar").value(true));
        }

        @Test
        void registrarParaUnidadeInexistenteRetorna404() throws Exception {
            when(unidadesClient.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Unidade 99"));

            registrar(novaNotificacao(99, LocalDate.now(relogio))).andExpect(status().isNotFound());
            assertThat(notificacoes.count()).isZero();
        }

        @Test
        void unidadesServiceForaDoArRetorna503ESemSalvar() throws Exception {
            when(unidadesClient.buscarPorId(1L)).thenThrow(new ServicoIndisponivelException("fora do ar"));

            registrar(novaNotificacao(1, LocalDate.now(relogio))).andExpect(status().isServiceUnavailable());
            assertThat(notificacoes.count()).isZero();
        }

        @Test
        void registrarComDataFuturaOuCamposVaziosRetorna400() throws Exception {
            registrar(novaNotificacao(1, LocalDate.now(relogio).plusDays(2)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.campos.dataOcorrencia").exists());
            registrar("{}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.campos.unidadeId").exists())
                    .andExpect(jsonPath("$.campos.descricao").exists());
        }

        @Test
        void listarComFiltrosOpcionaisECombinaveis() throws Exception {
            criarNotificacaoRecente(1, MARIA);
            Notificacao contestada = criarNotificacaoRecente(1, MARIA);
            criarNotificacaoRecente(3, JOAO);
            contestar(contestada.getId(), MARIA, "Não fui eu").andExpect(status().isCreated());

            mvc.perform(get("/admin/notificacoes")).andExpect(jsonPath("$", hasSize(3)));
            mvc.perform(get("/admin/notificacoes").param("unidadeId", "1")).andExpect(jsonPath("$", hasSize(2)));
            mvc.perform(get("/admin/notificacoes").param("status", "PENDENTE")).andExpect(jsonPath("$", hasSize(2)));
            mvc.perform(get("/admin/notificacoes").param("unidadeId", "1").param("status", "CONTESTADA"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].possuiContestacaoAberta").value(true));
            mvc.perform(get("/admin/notificacoes").param("status", "INVALIDO")).andExpect(status().isBadRequest());
        }

        @Test
        void detalheMostraContestacao() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "Estava viajando");

            mvc.perform(get("/admin/notificacoes/{id}", n.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.contestacao.texto").value("Estava viajando"))
                    .andExpect(jsonPath("$.contestacao.status").value("AGUARDANDO_ANALISE"));
            mvc.perform(get("/admin/notificacoes/999")).andExpect(status().isNotFound());
        }

        @Test
        void aceitarEncerraNotificacao() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "Estava viajando");

            responder(n.getId(), "aceitar", "")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ENCERRADA"))
                    .andExpect(jsonPath("$.contestacao.status").value("ACEITA"))
                    .andExpect(jsonPath("$.contestacao.dataAnalise").exists());
        }

        @Test
        void rejeitarExigeJustificativa() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "Estava viajando");

            responder(n.getId(), "rejeitar", "{\"justificativa\":\"  \"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.campos.justificativa").exists());

            responder(n.getId(), "rejeitar", "{\"justificativa\":\"Há vídeo da portaria\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ENCERRADA"))
                    .andExpect(jsonPath("$.contestacao.status").value("REJEITADA"))
                    .andExpect(jsonPath("$.contestacao.justificativaAdmin").value("Há vídeo da portaria"));
        }

        @Test
        void responderContestacaoJaAnalisadaRetorna409() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "Estava viajando");
            responder(n.getId(), "aceitar", "").andExpect(status().isOk());

            responder(n.getId(), "rejeitar", "{\"justificativa\":\"mudei de ideia\"}")
                    .andExpect(status().isConflict());
        }

        @Test
        void responderSemContestacaoRetorna422() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            responder(n.getId(), "aceitar", "").andExpect(status().isUnprocessableEntity());
        }

        @Test
        void listaTiposDeInfracao() throws Exception {
            mvc.perform(get("/admin/tipos-infracao"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].codigo").value("BARULHO"));
        }
    }

    // ---------------------------------------------------------------- proprietário

    @Nested
    class Proprietario {

        @Test
        void listaSoAsNotificacoesDasPropriasUnidades() throws Exception {
            criarNotificacaoRecente(1, MARIA);
            criarNotificacaoRecente(2, MARIA);
            criarNotificacaoRecente(3, JOAO);

            mvc.perform(get("/proprietario/notificacoes").header("X-User-Id", MARIA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
            mvc.perform(get("/proprietario/notificacoes").header("X-User-Id", JOAO))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        void notificacaoDeOutroProprietarioRetorna404() throws Exception {
            Notificacao doJoao = criarNotificacaoRecente(3, JOAO);

            mvc.perform(get("/proprietario/notificacoes/{id}", doJoao.getId()).header("X-User-Id", MARIA))
                    .andExpect(status().isNotFound());
            contestar(doJoao.getId(), MARIA, "não é minha").andExpect(status().isNotFound());
        }

        @Test
        void semIdentificacaoRetorna401() throws Exception {
            mvc.perform(get("/proprietario/notificacoes")).andExpect(status().isUnauthorized());
        }

        @Test
        void contestarDentroDoPrazoMudaParaContestada() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);

            contestar(n.getId(), MARIA, "Estava viajando")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("CONTESTADA"))
                    .andExpect(jsonPath("$.podeContestar").value(false))
                    .andExpect(jsonPath("$.contestacao.status").value("AGUARDANDO_ANALISE"));
        }

        @Test
        void contestarPelaSegundaVezRetorna409() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "primeira").andExpect(status().isCreated());

            contestar(n.getId(), MARIA, "segunda").andExpect(status().isConflict());
            assertThat(contestacoes.count()).isEqualTo(1);
        }

        @Test
        void contestarAposCincoDiasRetorna422() throws Exception {
            Notificacao antiga = criarNotificacao(1, MARIA, LocalDateTime.now(relogio).minusDays(5).minusMinutes(1));

            contestar(antiga.getId(), MARIA, "atrasado")
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("prazo")));
        }

        @Test
        void contestarNoUltimoMinutoDoPrazoAindaFunciona() throws Exception {
            Notificacao n = criarNotificacao(1, MARIA, LocalDateTime.now(relogio).minusDays(5).plusMinutes(1));
            contestar(n.getId(), MARIA, "no limite").andExpect(status().isCreated());
        }

        @Test
        void contestarNotificacaoEncerradaRetorna422() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "primeira");
            responder(n.getId(), "aceitar", "");

            contestar(n.getId(), MARIA, "de novo").andExpect(status().isUnprocessableEntity());
        }

        @Test
        void contestarSemTextoRetorna400() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, " ").andExpect(status().isBadRequest());
        }

        @Test
        void detalheMostraResultadoEJustificativaAposAnalise() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            contestar(n.getId(), MARIA, "Estava viajando");
            responder(n.getId(), "rejeitar", "{\"justificativa\":\"Há vídeo da portaria\"}");

            mvc.perform(get("/proprietario/notificacoes/{id}", n.getId()).header("X-User-Id", MARIA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.contestacao.status").value("REJEITADA"))
                    .andExpect(jsonPath("$.contestacao.justificativaAdmin").value("Há vídeo da portaria"));
        }

        @Test
        void notificacaoSemContestacaoTemContestacaoNula() throws Exception {
            Notificacao n = criarNotificacaoRecente(1, MARIA);
            mvc.perform(get("/proprietario/notificacoes/{id}", n.getId()).header("X-User-Id", MARIA))
                    .andExpect(jsonPath("$.contestacao").value(nullValue()));
        }
    }
}
