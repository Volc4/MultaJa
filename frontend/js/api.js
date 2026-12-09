/*
 * Cliente da API do MultaJá. Todas as telas falam SOMENTE com o gateway (porta 8080).
 * Guarda a sessão (token + usuário) no localStorage e envia "Authorization: Bearer <token>".
 */
const API_URL = window.MULTAJA_API_URL || `${location.protocol}//${location.hostname}:8080/api`;
const CHAVE_SESSAO = 'multaja.sessao';

/** Erro vindo da API, com o status HTTP e os erros por campo (quando houver). */
class ApiErro extends Error {
  constructor(status, mensagem, campos) {
    super(mensagem);
    this.status = status;
    this.campos = campos || {};
  }
}

const Sessao = {
  obter() {
    try {
      const sessao = JSON.parse(localStorage.getItem(CHAVE_SESSAO));
      if (!sessao || !sessao.token) return null;
      if (sessao.expiraEm && new Date(sessao.expiraEm) <= new Date()) {
        this.encerrar();
        return null;
      }
      return sessao;
    } catch {
      return null;
    }
  },
  salvar(respostaLogin) {
    localStorage.setItem(CHAVE_SESSAO, JSON.stringify(respostaLogin));
  },
  encerrar() {
    localStorage.removeItem(CHAVE_SESSAO);
  },
  /** Página inicial de cada perfil. */
  inicioDo(perfil) {
    return perfil === 'ADMIN' ? '/admin/notificacoes.html' : '/proprietario/notificacoes.html';
  },
};

/** Faz a requisição; em caso de erro lança ApiErro com a mensagem da API. */
async function api(caminho, { metodo = 'GET', corpo } = {}) {
  const headers = { Accept: 'application/json' };
  const sessao = Sessao.obter();
  if (sessao) headers.Authorization = `Bearer ${sessao.token}`;
  if (corpo !== undefined) headers['Content-Type'] = 'application/json';

  let resposta;
  try {
    resposta = await fetch(API_URL + caminho, {
      method: metodo,
      headers,
      body: corpo === undefined ? undefined : JSON.stringify(corpo),
    });
  } catch {
    throw new ApiErro(0, 'Não foi possível falar com o servidor. Verifique se o sistema está no ar.');
  }

  const texto = await resposta.text();
  const dados = texto ? JSON.parse(texto) : null;

  if (!resposta.ok) {
    // Token ausente, inválido ou expirado: volta para o login (exceto no próprio login)
    if (resposta.status === 401 && caminho !== '/auth/login') {
      Sessao.encerrar();
      location.href = '/index.html?sessao=expirada';
      return new Promise(() => {}); // interrompe a tela enquanto redireciona
    }
    const mensagem = (dados && dados.mensagem) || mensagemPadrao(resposta.status);
    throw new ApiErro(resposta.status, mensagem, dados && dados.campos);
  }
  return dados;
}

function mensagemPadrao(status) {
  return {
    403: 'Você não tem permissão para esta ação.',
    404: 'Registro não encontrado.',
    503: 'Um dos serviços está indisponível no momento. Tente novamente em instantes.',
  }[status] || `Erro inesperado (HTTP ${status}).`;
}

/**
 * Protege a página: sem sessão → login; perfil errado → página do próprio perfil.
 * Também preenche o cabeçalho com o nome do usuário e o botão "Sair".
 */
function exigirPerfil(perfil) {
  const sessao = Sessao.obter();
  if (!sessao) {
    location.replace('/index.html');
    throw new Error('sem sessão');
  }
  if (sessao.usuario.perfil !== perfil) {
    location.replace(Sessao.inicioDo(sessao.usuario.perfil));
    throw new Error('perfil incorreto');
  }
  const nome = document.getElementById('usuario-nome');
  if (nome) nome.textContent = sessao.usuario.nome;
  const sair = document.getElementById('sair');
  if (sair) {
    sair.addEventListener('click', () => {
      Sessao.encerrar();
      location.href = '/index.html';
    });
  }
  return sessao;
}
