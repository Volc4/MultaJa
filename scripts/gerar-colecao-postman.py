"""Gera postman/MultaJa.postman_collection.json (formato Postman v2.1).

Uso, a partir da raiz do repositório:  python3 scripts/gerar-colecao-postman.py
Depois, no Postman: Import → escolha o arquivo gerado.
"""
import json
from pathlib import Path


def requisicao(nome, metodo, caminho, token=None, corpo=None, testes=None, descricao=""):
    headers = []
    if corpo is not None:
        headers.append({"key": "Content-Type", "value": "application/json"})
    if token:
        headers.append({"key": "Authorization", "value": "Bearer {{" + token + "}}"})
    item = {
        "name": nome,
        "request": {
            "method": metodo,
            "header": headers,
            "url": {"raw": "{{baseUrl}}" + caminho, "host": ["{{baseUrl}}"],
                    "path": [p for p in caminho.split("?")[0].split("/") if p]},
            "description": descricao,
        },
    }
    if "?" in caminho:
        consulta = caminho.split("?", 1)[1]
        item["request"]["url"]["query"] = [
            {"key": k, "value": v} for k, v in (par.split("=", 1) for par in consulta.split("&"))]
    if corpo is not None:
        item["request"]["body"] = {"mode": "raw", "raw": json.dumps(corpo, ensure_ascii=False, indent=2)}
    if testes:
        item["event"] = [{"listen": "test", "script": {"type": "text/javascript", "exec": testes}}]
    return item


def espera(status):
    return [f'pm.test("HTTP {status}", () => pm.response.to.have.status({status}));']


def login(nome, email, senha, variavel):
    return requisicao(nome, "POST", "/auth/login", corpo={"email": email, "senha": senha}, testes=espera(200) + [
        f'pm.collectionVariables.set("{variavel}", pm.response.json().token);'])


nova = {"unidadeId": 1, "tipoInfracao": "BARULHO", "descricao": "Som alto após as 22h.",
        "dataOcorrencia": "2026-01-10"}

colecao = {
    "info": {
        "name": "MultaJá",
        "description": "Casos da seção 8 do README. Rode a pasta '0. Login' primeiro: os tokens ficam salvos "
                       "nas variáveis da coleção. Todas as chamadas passam pelo gateway (baseUrl).",
        "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json",
    },
    "variable": [
        {"key": "baseUrl", "value": "http://localhost:8080/api"},
        {"key": "tokenAdmin", "value": ""},
        {"key": "tokenMaria", "value": ""},
        {"key": "tokenJoao", "value": ""},
        {"key": "notificacaoId", "value": "1"},
    ],
    "item": [
        {"name": "0. Login", "item": [
            login("Login admin", "admin@multaja.com", "admin123", "tokenAdmin"),
            login("Login Maria (2 unidades)", "maria@multaja.com", "maria123", "tokenMaria"),
            login("Login João", "joao@multaja.com", "joao123", "tokenJoao"),
            requisicao("Senha errada → 401", "POST", "/auth/login",
                       corpo={"email": "admin@multaja.com", "senha": "errada"}, testes=espera(401)),
        ]},
        {"name": "1. Acesso", "item": [
            requisicao("Sem token → 401", "GET", "/admin/notificacoes", testes=espera(401)),
            requisicao("Proprietário em rota de admin → 403", "GET", "/admin/notificacoes", "tokenMaria",
                       testes=espera(403)),
            requisicao("Admin em rota de proprietário → 403", "GET", "/proprietario/notificacoes", "tokenAdmin",
                       testes=espera(403)),
        ]},
        {"name": "2. Administrador", "item": [
            requisicao("Unidades (apoio ao formulário)", "GET", "/admin/unidades", "tokenAdmin", testes=espera(200)),
            requisicao("Tipos de infração", "GET", "/admin/tipos-infracao", "tokenAdmin", testes=espera(200)),
            requisicao("RF-A02 Registrar notificação → 201", "POST", "/admin/notificacoes", "tokenAdmin",
                       corpo={**nova, "dataOcorrencia": "2026-01-10"}, testes=espera(201) + [
                           'pm.collectionVariables.set("notificacaoId", pm.response.json().id);',
                           'pm.test("PENDENTE", () => pm.expect(pm.response.json().status).to.eql("PENDENTE"));']),
            requisicao("Unidade inexistente → 404", "POST", "/admin/notificacoes", "tokenAdmin",
                       corpo={**nova, "unidadeId": 999, "dataOcorrencia": "2026-01-10"}, testes=espera(404)),
            requisicao("RF-A03 Listar (sem filtros)", "GET", "/admin/notificacoes", "tokenAdmin", testes=espera(200)),
            requisicao("RF-A03 Listar por unidade e status", "GET", "/admin/notificacoes?unidadeId=1&status=PENDENTE",
                       "tokenAdmin", testes=espera(200)),
            requisicao("RF-A04 Detalhe", "GET", "/admin/notificacoes/{{notificacaoId}}", "tokenAdmin",
                       testes=espera(200)),
        ]},
        {"name": "3. Proprietário", "item": [
            requisicao("RF-P02 Minhas notificações (Maria)", "GET", "/proprietario/notificacoes", "tokenMaria",
                       testes=espera(200)),
            requisicao("Notificação de outro proprietário → 404", "GET", "/proprietario/notificacoes/{{notificacaoId}}",
                       "tokenJoao", testes=espera(404)),
            requisicao("RF-P03 Contestar → 201", "POST", "/proprietario/notificacoes/{{notificacaoId}}/contestacao",
                       "tokenMaria", corpo={"texto": "Eu estava viajando nesse dia."}, testes=espera(201)),
            requisicao("Contestar de novo → 409", "POST", "/proprietario/notificacoes/{{notificacaoId}}/contestacao",
                       "tokenMaria", corpo={"texto": "Segunda tentativa."}, testes=espera(409)),
            requisicao("Contestar com prazo expirado (seed #2) → 422", "POST",
                       "/proprietario/notificacoes/2/contestacao", "tokenMaria", corpo={"texto": "Atrasado."},
                       testes=espera(422)),
        ]},
        {"name": "4. Análise da contestação", "item": [
            requisicao("Rejeitar sem justificativa → 400", "POST",
                       "/admin/notificacoes/{{notificacaoId}}/contestacao/rejeitar", "tokenAdmin",
                       corpo={"justificativa": ""}, testes=espera(400)),
            requisicao("RF-A05 Rejeitar com justificativa", "POST",
                       "/admin/notificacoes/{{notificacaoId}}/contestacao/rejeitar", "tokenAdmin",
                       corpo={"justificativa": "As câmeras mostram o morador no local."}, testes=espera(200)),
            requisicao("Responder de novo → 409", "POST",
                       "/admin/notificacoes/{{notificacaoId}}/contestacao/aceitar", "tokenAdmin", corpo={},
                       testes=espera(409)),
            requisicao("Contestar notificação encerrada → 422", "POST",
                       "/proprietario/notificacoes/{{notificacaoId}}/contestacao", "tokenMaria",
                       corpo={"texto": "x"}, testes=espera(422)),
            requisicao("RF-P04 Ver resultado (Maria)", "GET", "/proprietario/notificacoes/{{notificacaoId}}",
                       "tokenMaria", testes=espera(200)),
            requisicao("RF-A05 Aceitar (seed #3, João)", "POST", "/admin/notificacoes/3/contestacao/aceitar",
                       "tokenAdmin", corpo={"justificativa": "Imagens confirmam a versão do morador."},
                       testes=espera(200)),
        ]},
    ],
}

destino = Path("postman/MultaJa.postman_collection.json")
destino.parent.mkdir(exist_ok=True)
destino.write_text(json.dumps(colecao, ensure_ascii=False, indent=2), encoding="utf-8")
print("gerado:", destino)
