# Roteiro de testes do MultaJá

Guia para testar o sistema do zero, numa máquina que nunca rodou o projeto.
Tempo estimado: ~15 min para subir (na primeira vez) + ~20 min de testes.

## 1. O que instalar

- **Git**
- **Docker Desktop**, aberto e com "Engine running" (confira com `docker info`, que não pode dar erro)
- **Python 3**, só se quiser rodar o teste automático do passo 5 (opcional)

Não é preciso instalar Java nem Gradle: tudo compila dentro do Docker.

## 2. Baixar e configurar

```bash
git clone https://github.com/Volc4/MultaJa.git
cd MultaJa
```

Crie o arquivo `.env` a partir do modelo:

- Windows (PowerShell): `Copy-Item .env.example .env`
- Linux/Mac: `cp .env.example .env`

Abra o `.env` e troque o valor de `JWT_SECRET` por qualquer texto aleatório com **pelo menos 32 caracteres** (sem espaços).

## 3. Subir o sistema

Compile um serviço por vez. Compilar todos juntos pode estourar a memória do Docker e falhar com `BUILD FAILED`.

```bash
docker compose build eureka-server
docker compose build usuarios-service
docker compose build unidades-service
docker compose build notificacoes-service
docker compose build gateway
docker compose build frontend
docker compose up -d
```

Confira com `docker compose ps`: todos devem estar `Up` (os bancos e o Eureka como `healthy`).
**Espere uns 60 segundos** depois de subir: os serviços ainda estão se registrando no Eureka e, antes disso, o login pode falhar.

| O quê | Endereço |
|---|---|
| Sistema (frontend) | http://localhost:3000 |
| Painel do Eureka | http://localhost:8761 (devem aparecer 4 serviços) |

**Usuários:**

| E-mail | Senha | Perfil | Unidades |
|---|---|---|---|
| admin@multaja.com | admin123 | Administrador | — |
| maria@multaja.com | maria123 | Proprietária | Bloco A - 101, Bloco A - 102 |
| joao@multaja.com | joao123 | Proprietário | Bloco B - 201 |

**Notificações que já vêm no sistema:** #1 e #2 são da Maria (a #2 está com o prazo de contestação vencido); #3 e #4 são do João (a #3 tem contestação aguardando análise; a #4 já está encerrada).

## 4. Testes pela interface

Faça **na ordem**: alguns passos dependem do anterior. Marque cada item e anote o que der diferente do esperado.

### Parte 1: Login
- [ ] Entrar como admin com a senha **errada** → mensagem de erro, não entra
- [ ] Entrar como admin com a senha certa → abre a lista de **Notificações**
- [ ] Clicar em **Sair** → volta para o login

### Parte 2: Proprietária (Maria)
- [ ] **Minhas notificações** mostra **só** as da Maria (Bloco A - 101 e A - 102), nenhuma do João
- [ ] Abrir a **#2** (prazo vencido) → **não** aparece o formulário de contestação
- [ ] Abrir a **#1** → aparece o formulário "Por que você discorda desta notificação?"
- [ ] Enviar a contestação com o texto **vazio** → erro
- [ ] Escrever um texto e enviar → sucesso; a notificação fica **CONTESTADA** e o formulário some (só é permitida uma contestação)
- [ ] Na barra de endereço, abrir `localhost:3000/proprietario/detalhe.html?id=3` (do João) → erro de "não encontrada"
- [ ] Sair

### Parte 3: Administrador
**Registrar notificação**
- [ ] **Nova notificação**: o campo Unidade lista as 3 unidades e o Tipo de infração tem opções
- [ ] Tentar registrar com campos vazios → erro
- [ ] Data da ocorrência **no futuro** → erro
- [ ] Preencher tudo certo → abre o detalhe da nova notificação com status **PENDENTE**

**Listagem e filtros**
- [ ] A lista mostra as notificações de **todos** (Maria e João)
- [ ] Filtrar só por **Unidade** → só aparecem as daquela unidade
- [ ] Filtrar só por **Status** → só aparecem as daquele status
- [ ] Usar os dois filtros juntos; depois **Limpar filtros** → volta a lista completa
- [ ] As notificações com contestação aberta (#1 e #3) aparecem sinalizadas

**Responder contestação**
- [ ] Abrir a **#3** → mostra a contestação (texto, data de envio, "aguardando análise")
- [ ] **Rejeitar contestação** sem justificativa → erro (justificativa é obrigatória)
- [ ] Rejeitar **com** justificativa → contestação **REJEITADA**, notificação **ENCERRADA**, botões somem
- [ ] Abrir a **#1** (contestada pela Maria na Parte 2) → **Aceitar contestação** → **ACEITA** / **ENCERRADA**
- [ ] Abrir a **#4** → já encerrada, sem botões de resposta
- [ ] Sair

### Parte 4: Proprietários veem o resultado
- [ ] Maria abre a **#1** → mostra **ACEITA** / **ENCERRADA**
- [ ] Entrar como João, abrir a **#3** → mostra **REJEITADA** com a justificativa escrita na Parte 3
- [ ] João vê **só** as notificações dele (Bloco B - 201)

### Parte 5: Permissões
- [ ] Logado como **Maria**, abrir `localhost:3000/admin/notificacoes.html` → é mandada de volta para **Minhas notificações** (não vê a tela do admin)
- [ ] Logado como **admin**, abrir `localhost:3000/proprietario/notificacoes.html` → é mandado de volta para a lista do admin
- [ ] Sem estar logado, abrir `localhost:3000/admin/notificacoes.html` → vai para a tela de login

### Parte 6: Resiliência (serviço fora do ar)
- [ ] No terminal: `docker compose stop unidades-service` e esperar ~30 s
- [ ] Como admin, tentar **registrar** uma notificação → mensagem de serviço indisponível; nada é salvo
- [ ] A **lista** de notificações continua abrindo normalmente
- [ ] `docker compose start unidades-service`, esperar ~60 s → o registro volta a funcionar

## 5. Teste automático (opcional)

Roda 38 verificações direto na API, incluindo a resiliência:

```bash
python scripts/testar-api.py --resiliencia
```

(No Linux/Mac pode ser `python3`.) No fim deve aparecer `38/38 verificações passaram`.
Ele altera os dados, então rode **depois** dos testes pela interface, ou zere os dados antes de testar à mão (passo 6).

## 6. Zerar os dados e desligar

- Voltar aos dados originais: `docker compose down -v` e depois `docker compose up -d`
- Só desligar: `docker compose down`

## Se algo der errado

| Problema | O que fazer |
|---|---|
| `BUILD FAILED` ao compilar | Compile um serviço por vez, como no passo 3 |
| `./gradlew: not found` | O repositório foi clonado com quebras de linha do Windows. Rode `git rm --cached -r . -q` e depois `git reset --hard` (o `.gitattributes` corrige) |
| Login falha logo depois de subir | Espere mais 30–60 s e tente de novo |
| Porta 3000, 8080 ou 8761 em uso | Feche o programa que está usando a porta |
| Outro erro | Anote o passo, tire print da tela e rode `docker compose logs <serviço>` (ex.: `docker compose logs notificacoes-service`) |
