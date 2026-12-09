/* Funções de apoio às telas: formatação, rótulos, mensagens e segurança contra XSS. */

/** Escapa texto digitado por usuários antes de colocá-lo no HTML (evita injeção de scripts). */
function esc(valor) {
  return String(valor ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

/** "2026-12-09" → "09/12/2026" (sem converter fuso, a data é a informada). */
function formatarData(iso) {
  if (!iso) return '—';
  const [ano, mes, dia] = iso.slice(0, 10).split('-');
  return `${dia}/${mes}/${ano}`;
}

/** "2026-12-09T14:30:00" → "09/12/2026 14:30" (horário de Brasília, como vem da API). */
function formatarDataHora(iso) {
  if (!iso) return '—';
  return `${formatarData(iso)} ${iso.slice(11, 16)}`;
}

const STATUS_NOTIFICACAO = {
  PENDENTE: { texto: 'Pendente', classe: 'pendente' },
  CONTESTADA: { texto: 'Contestada', classe: 'contestada' },
  ENCERRADA: { texto: 'Encerrada', classe: 'encerrada' },
};

const STATUS_CONTESTACAO = {
  AGUARDANDO_ANALISE: { texto: 'Aguardando análise', classe: 'contestada' },
  ACEITA: { texto: 'Aceita', classe: 'aceita' },
  REJEITADA: { texto: 'Rejeitada', classe: 'rejeitada' },
};

function selo(mapa, status) {
  const info = mapa[status] || { texto: status, classe: '' };
  return `<span class="selo selo-${info.classe}">${esc(info.texto)}</span>`;
}

const seloNotificacao = (status) => selo(STATUS_NOTIFICACAO, status);
const seloContestacao = (status) => selo(STATUS_CONTESTACAO, status);

/** Mostra uma mensagem num elemento .aviso (tipo: "erro" ou "sucesso"). */
function mostrarAviso(elemento, mensagem, tipo = 'erro') {
  elemento.className = `aviso aviso-${tipo}`;
  elemento.textContent = mensagem;
  elemento.hidden = false;
}

function esconderAviso(elemento) {
  elemento.hidden = true;
}

/** Exibe a mensagem de um ApiErro e marca os campos inválidos do formulário. */
function mostrarErroDaApi(aviso, erro, formulario) {
  if (formulario) {
    formulario.querySelectorAll('.campo-erro').forEach((el) => el.remove());
    formulario.querySelectorAll('.invalido').forEach((el) => el.classList.remove('invalido'));
  }
  const campos = erro.campos || {};
  const detalhes = Object.entries(campos);
  mostrarAviso(aviso, detalhes.length ? 'Corrija os campos destacados.' : erro.message);

  if (!formulario) return;
  for (const [campo, msg] of detalhes) {
    const entrada = formulario.querySelector(`[name="${campo}"]`);
    if (!entrada) continue;
    entrada.classList.add('invalido');
    const dica = document.createElement('small');
    dica.className = 'campo-erro';
    dica.textContent = msg;
    entrada.insertAdjacentElement('afterend', dica);
  }
}

/** Lê ?id= da URL. */
function idDaUrl() {
  const id = Number(new URLSearchParams(location.search).get('id'));
  return Number.isInteger(id) && id > 0 ? id : null;
}

/** Desabilita o botão enquanto a ação roda (evita clique duplo). */
async function comBotaoOcupado(botao, acao) {
  const textoOriginal = botao.textContent;
  botao.disabled = true;
  botao.textContent = 'Aguarde…';
  try {
    return await acao();
  } finally {
    botao.disabled = false;
    botao.textContent = textoOriginal;
  }
}
