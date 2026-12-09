#!/usr/bin/env python3
"""
Executa o checklist de testes do README (seção 8) contra o sistema rodando,
sempre através do gateway, como o frontend faz.

Uso (com o sistema no ar via docker compose):
    python3 scripts/testar-api.py                 # testes funcionais
    python3 scripts/testar-api.py --resiliencia   # também derruba e religa o unidades-service

Só usa a biblioteca padrão do Python.
"""
import argparse
import json
import subprocess
import sys
import time
import urllib.error
import urllib.request
from datetime import date, timedelta

GATEWAY = "http://localhost:8080/api"

resultados = {"ok": 0, "falhou": 0}


def chamar(metodo, caminho, token=None, corpo=None, headers=None):
    """Faz a requisição e devolve (status, json_ou_None)."""
    dados = json.dumps(corpo).encode() if corpo is not None else None
    req = urllib.request.Request(GATEWAY + caminho, data=dados, method=metodo)
    req.add_header("Accept", "application/json")
    if dados is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    for nome, valor in (headers or {}).items():
        req.add_header(nome, valor)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            texto = resp.read().decode()
            return resp.status, json.loads(texto) if texto else None
    except urllib.error.HTTPError as erro:
        texto = erro.read().decode()
        try:
            return erro.code, json.loads(texto) if texto else None
        except json.JSONDecodeError:
            return erro.code, None


def verificar(descricao, condicao, detalhe=""):
    if condicao:
        resultados["ok"] += 1
        print(f"  \033[32m✔\033[0m {descricao}")
    else:
        resultados["falhou"] += 1
        print(f"  \033[31m✘ {descricao}\033[0m {detalhe}")


def esperar_status(descricao, esperado, resposta):
    status, corpo = resposta
    verificar(f"{descricao} → {esperado}", status == esperado,
              f"(recebido {status}: {corpo.get('mensagem') if isinstance(corpo, dict) else corpo})")
    return corpo


def login(email, senha):
    status, corpo = chamar("POST", "/auth/login", corpo={"email": email, "senha": senha})
    if status != 200:
        sys.exit(f"Não foi possível fazer login como {email} (HTTP {status}). O sistema está no ar?")
    return corpo["token"]


def nova_notificacao(token, unidade_id):
    return chamar("POST", "/admin/notificacoes", token, {
        "unidadeId": unidade_id, "tipoInfracao": "BARULHO",
        "descricao": "Teste automático", "dataOcorrencia": date.today().isoformat()})


def aguardar_sistema(segundos=180):
    print(f"Aguardando o sistema responder em {GATEWAY} …")
    limite = time.time() + segundos
    while time.time() < limite:
        try:
            status, _ = chamar("POST", "/auth/login", corpo={"email": "admin@multaja.com", "senha": "admin123"})
        except OSError:
            # Gateway ainda subindo: conexão recusada/encerrada sem resposta. Tenta de novo.
            status = None
        if status == 200:
            return
        time.sleep(3)
    sys.exit("O sistema não respondeu a tempo. Veja: docker compose ps  /  docker compose logs")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--resiliencia", action="store_true", help="derruba e religa o unidades-service")
    args = parser.parse_args()

    aguardar_sistema()
    admin = login("admin@multaja.com", "admin123")
    maria = login("maria@multaja.com", "maria123")
    joao = login("joao@multaja.com", "joao123")

    print("\nAutenticação e acesso")
    esperar_status("Login com senha errada", 401,
                   chamar("POST", "/auth/login", corpo={"email": "admin@multaja.com", "senha": "errada"}))
    esperar_status("Requisição sem token", 401, chamar("GET", "/admin/notificacoes"))
    esperar_status("Token adulterado", 401, chamar("GET", "/admin/notificacoes", admin[:-4] + "abcd"))
    esperar_status("Proprietário chamando /api/admin/…", 403, chamar("GET", "/admin/notificacoes", maria))
    esperar_status("Admin chamando /api/proprietario/…", 403, chamar("GET", "/proprietario/notificacoes", admin))
    _, lista_falsa = chamar("GET", "/proprietario/notificacoes", maria, headers={"X-User-Id": "3"})
    verificar("Header X-User-Id forjado é ignorado (Maria continua vendo só as dela)",
              isinstance(lista_falsa, list) and all(n["proprietarioId"] == 2 for n in lista_falsa))

    print("\nAdministrador")
    unidades = esperar_status("Listar unidades", 200, chamar("GET", "/admin/unidades", admin))
    verificar("Seed tem 3 unidades", isinstance(unidades, list) and len(unidades) == 3)
    criada = esperar_status("Registrar notificação", 201, nova_notificacao(admin, 1))
    verificar("Nova notificação fica PENDENTE e vinculada à Maria",
              criada and criada["status"] == "PENDENTE" and criada["proprietarioId"] == 2)
    esperar_status("Registrar para unidade inexistente", 404, nova_notificacao(admin, 999))
    esperar_status("Registrar com data futura", 400, chamar("POST", "/admin/notificacoes", admin, {
        "unidadeId": 1, "tipoInfracao": "LIXO", "descricao": "x",
        "dataOcorrencia": (date.today() + timedelta(days=3)).isoformat()}))

    todas = esperar_status("Listar sem filtros", 200, chamar("GET", "/admin/notificacoes", admin))
    por_unidade = esperar_status("Listar só por unidade", 200, chamar("GET", "/admin/notificacoes?unidadeId=1", admin))
    por_status = esperar_status("Listar só por status", 200, chamar("GET", "/admin/notificacoes?status=PENDENTE", admin))
    ambos = esperar_status("Listar com os dois filtros", 200,
                           chamar("GET", "/admin/notificacoes?unidadeId=1&status=PENDENTE", admin))
    verificar("Filtros aplicados corretamente",
              all(n["unidadeId"] == 1 for n in por_unidade)
              and all(n["status"] == "PENDENTE" for n in por_status)
              and all(n["unidadeId"] == 1 and n["status"] == "PENDENTE" for n in ambos)
              and len(todas) >= len(por_unidade))

    print("\nProprietário")
    da_maria = esperar_status("Maria lista as notificações dela", 200, chamar("GET", "/proprietario/notificacoes", maria))
    verificar("Lista só das unidades da Maria (A-101 e A-102)",
              da_maria and {n["unidadeId"] for n in da_maria} <= {1, 2})
    do_joao = [n for n in todas if n["proprietarioId"] == 3]
    if do_joao:
        esperar_status("Maria abrindo notificação do João", 404,
                       chamar("GET", f"/proprietario/notificacoes/{do_joao[0]['id']}", maria))

    nid = criada["id"]
    contestada = esperar_status("Contestar dentro do prazo", 201,
                                chamar("POST", f"/proprietario/notificacoes/{nid}/contestacao", maria,
                                       {"texto": "Eu estava viajando nesse dia."}))
    verificar("Notificação ficou CONTESTADA", contestada and contestada["status"] == "CONTESTADA")
    esperar_status("Contestar pela segunda vez", 409,
                   chamar("POST", f"/proprietario/notificacoes/{nid}/contestacao", maria, {"texto": "de novo"}))
    vencida = next((n for n in da_maria if n["status"] == "PENDENTE" and n["prazoExpirado"]), None)
    if vencida:
        esperar_status("Contestar após 5 dias", 422,
                       chamar("POST", f"/proprietario/notificacoes/{vencida['id']}/contestacao", maria, {"texto": "x"}))
    else:
        verificar("Seed tem uma notificação com prazo expirado", False, "(nenhuma encontrada)")

    print("\nAnálise da contestação (administrador)")
    detalhe = esperar_status("Detalhe mostra a contestação", 200, chamar("GET", f"/admin/notificacoes/{nid}", admin))
    verificar("Contestação aguardando análise",
              detalhe and detalhe["contestacao"] and detalhe["contestacao"]["status"] == "AGUARDANDO_ANALISE")
    esperar_status("Rejeitar sem justificativa", 400,
                   chamar("POST", f"/admin/notificacoes/{nid}/contestacao/rejeitar", admin, {"justificativa": ""}))
    rejeitada = esperar_status("Rejeitar com justificativa", 200,
                               chamar("POST", f"/admin/notificacoes/{nid}/contestacao/rejeitar", admin,
                                      {"justificativa": "As câmeras mostram o morador no local."}))
    verificar("REJEITADA / ENCERRADA", rejeitada and rejeitada["status"] == "ENCERRADA"
              and rejeitada["contestacao"]["status"] == "REJEITADA")
    esperar_status("Responder contestação já analisada", 409,
                   chamar("POST", f"/admin/notificacoes/{nid}/contestacao/aceitar", admin, {}))
    esperar_status("Contestar notificação ENCERRADA", 422,
                   chamar("POST", f"/proprietario/notificacoes/{nid}/contestacao", maria, {"texto": "x"}))
    final = esperar_status("Proprietária vê o resultado", 200, chamar("GET", f"/proprietario/notificacoes/{nid}", maria))
    verificar("Detalhe mostra resultado e justificativa",
              final and final["contestacao"]["justificativaAdmin"] == "As câmeras mostram o morador no local.")

    outra = nova_notificacao(admin, 1)[1]
    chamar("POST", f"/proprietario/notificacoes/{outra['id']}/contestacao", maria, {"texto": "Não fui eu."})
    aceita = esperar_status("Aceitar contestação", 200,
                            chamar("POST", f"/admin/notificacoes/{outra['id']}/contestacao/aceitar", admin, {}))
    verificar("ACEITA / ENCERRADA", aceita and aceita["status"] == "ENCERRADA"
              and aceita["contestacao"]["status"] == "ACEITA")

    if args.resiliencia:
        print("\nResiliência (derrubando o unidades-service)")
        subprocess.run(["docker", "compose", "stop", "unidades-service"], check=True, capture_output=True)
        try:
            time.sleep(2)
            esperar_status("Registrar com unidades-service fora do ar", 503, nova_notificacao(admin, 1))
            esperar_status("Listagem do admin continua funcionando", 200, chamar("GET", "/admin/notificacoes", admin))
            esperar_status("Listagem do proprietário continua funcionando", 200,
                           chamar("GET", "/proprietario/notificacoes", maria))
        finally:
            subprocess.run(["docker", "compose", "start", "unidades-service"], check=True, capture_output=True)
            print("  (unidades-service religado)")

    total = resultados["ok"] + resultados["falhou"]
    cor = "\033[32m" if resultados["falhou"] == 0 else "\033[31m"
    print(f"\n{cor}{resultados['ok']}/{total} verificações passaram\033[0m")
    sys.exit(1 if resultados["falhou"] else 0)


if __name__ == "__main__":
    main()
