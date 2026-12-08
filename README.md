# MultaJá — Roteiro de Implementação

Sistema web para gerenciar notificações de infração em condomínio, com arquitetura de **microsserviços** em **Spring Boot 3 + Spring Cloud**, seguindo o padrão apresentado nas aulas da disciplina.

Este documento é o **guia passo a passo** do desenvolvimento. Marque os itens `[x]` conforme forem concluídos.

---

## Sumário

1. [Visão geral](#1-visão-geral)
2. [Arquitetura](#2-arquitetura)
3. [Modelo de dados](#3-modelo-de-dados)
4. [Regras de negócio](#4-regras-de-negócio)
5. [Endpoints](#5-endpoints)
6. [Segurança (JWT)](#6-segurança-jwt)
7. [Passo a passo](#7-passo-a-passo)
8. [Checklist de testes](#8-checklist-de-testes)
9. [Decisões de projeto](#9-decisões-de-projeto)
10. [Dúvidas em aberto](#10-dúvidas-em-aberto)

---

## 1. Visão geral

**Perfis de usuário**

| Perfil | Quem é | O que faz |
|---|---|---|
| **Administrador** | Síndico ou gestor | Registra notificações, lista com filtros, vê detalhes e responde contestações |
| **Proprietário** | Morador titular de uma ou mais unidades | Vê as notificações das suas unidades, contesta dentro do prazo e acompanha o resultado |

**Requisitos funcionais**

| Código | Descrição |
|---|---|
| RF-A01 | Login do administrador (e-mail e senha) → JWT. Credenciais inválidas → **401** |
| RF-A02 | Registrar notificação (unidade, tipo, descrição, data da ocorrência) → status **Pendente**, vinculada ao proprietário da unidade |
| RF-A03 | Listar todas as notificações com filtro por unidade e status, indicando se há contestação aberta |
| RF-A04 | Ver detalhes da notificação e da contestação associada (texto, data de envio, status) |
| RF-A05 | Responder contestação **Aguardando análise**: aceitar ou rejeitar (com justificativa). Nos dois casos a notificação fica **Encerrada** |
| RF-P01 | Login do proprietário → JWT que restringe o acesso às suas unidades |
| RF-P02 | Listar as notificações das próprias unidades |
| RF-P03 | Contestar: status **Pendente**, dentro de **5 dias corridos após o registro**, no máximo **uma** contestação por notificação |
| RF-P04 | Acompanhar status, resultado e justificativa da contestação |

**Fora do escopo:** cadastro de moradores e unidades (usar seed), e-mails e push, pagamento de multas, relatórios e exportação.

---

## 2. Arquitetura

```
              Frontend (React / HTML+JS)
                         │
                ┌────────▼────────┐
                │   API Gateway   │ :8080  ← única porta exposta; valida JWT
                └────────┬────────┘
                         │  descobre os serviços via Eureka (:8761)
     ┌───────────────────┼─────────────────────┐
     ▼                   ▼                     ▼
usuarios-service   unidades-service    notificacoes-service
     :8081              :8082                 :8083
     │                   │                     │
 pg-usuarios        pg-unidades         pg-notificacoes
```

### Componentes

| Componente | Responsabilidade | Banco |
|---|---|---|
| **eureka-server** | Service Discovery: registro das instâncias | — |
| **gateway** | Porta única, roteamento, validação do JWT, controle por perfil, CORS | — |
| **usuarios-service** | Login e emissão do JWT | `pg-usuarios` |
| **unidades-service** | Consulta de unidades (somente seed) | `pg-unidades` |
| **notificacoes-service** | Notificações e contestações (núcleo do negócio) | `pg-notificacoes` |

### Camadas de cada microsserviço

```
Controller  →  Service  →  Repository  →  Database
                  ↕             ↕
                 DTO         Entities
```

- **Controller:** recebe e devolve DTOs e valida a entrada (`@Valid`). Não contém regra de negócio.
- **Service:** regras de negócio, transações (`@Transactional`), chamadas a outros serviços.
- **Repository:** Spring Data JPA.
- **DTO:** entidades nunca são expostas diretamente na API.
- **Tratamento de erros:** `@RestControllerAdvice` com exceções próprias.

### Princípios obrigatórios (aulas 3 e 4)

- **Um banco por serviço.** É proibido um serviço acessar o banco de outro.
- **Comunicação entre serviços somente via HTTP/REST** (OpenFeign + Eureka).
- **Dentro do Docker nunca use `localhost`** para falar com outro container. Use o nome do serviço.
- **Circuit Breaker (Resilience4j)** nas chamadas entre serviços.

### Tecnologias

- Java 17
- Spring Boot 3 (Web, Data JPA, Validation)
- Spring Cloud (Gateway, Netflix Eureka, OpenFeign, Circuit Breaker Resilience4j)
- PostgreSQL (um container por serviço)
- Biblioteca JWT (ex.: jjwt)
- BCrypt para as senhas
- Docker + Docker Compose

### Estrutura do repositório

```
MultaJa/
├── README.md
├── docker-compose.yml
├── spring-cloud/
│   ├── eureka-server/
│   └── gateway/
├── microservices/
│   ├── usuarios-service/
│   ├── unidades-service/
│   └── notificacoes-service/
└── frontend/
```

---

## 3. Modelo de dados

> Entre serviços **não existe chave estrangeira**. Referências a dados de outro serviço são guardadas como IDs simples (`Long`).

### usuarios-service

**Usuario**

| Campo | Tipo | Observação |
|---|---|---|
| id | Long | PK |
| nome | String | |
| email | String | único |
| senha | String | hash BCrypt |
| perfil | enum `Perfil` | `ADMIN`, `PROPRIETARIO` |

### unidades-service

**Unidade**

| Campo | Tipo | Observação |
|---|---|---|
| id | Long | PK |
| identificacao | String | ex.: "Bloco A - 101" |
| proprietarioId | Long | id do usuário no usuarios-service (sem FK) |

### notificacoes-service

**Notificacao**

| Campo | Tipo | Observação |
|---|---|---|
| id | Long | PK |
| unidadeId | Long | referência ao unidades-service |
| identificacaoUnidade | String | cópia, para exibir sem chamar outro serviço |
| proprietarioId | Long | **copiado da unidade no momento do registro** |
| tipoInfracao | enum `TipoInfracao` | `BARULHO`, `ANIMAIS`, `LIXO`, `OUTROS`… |
| descricao | String | |
| dataOcorrencia | LocalDate | informada pelo admin |
| dataRegistro | LocalDateTime | gerada pelo sistema; **base do prazo de 5 dias** |
| status | enum `StatusNotificacao` | `PENDENTE`, `CONTESTADA`, `ENCERRADA` |

**Contestacao**

| Campo | Tipo | Observação |
|---|---|---|
| id | Long | PK |
| notificacao | Notificacao | `@OneToOne`, **unique**: no máximo uma por notificação |
| texto | String | texto livre do proprietário |
| dataEnvio | LocalDateTime | |
| status | enum `StatusContestacao` | `AGUARDANDO_ANALISE`, `ACEITA`, `REJEITADA` |
| justificativaAdmin | String | obrigatória na rejeição |
| dataAnalise | LocalDateTime | |

### Seed (dados iniciais)

- **usuarios:** 1 administrador e 2 proprietários (senhas em BCrypt)
- **unidades:** 3 a 4 unidades, com **um proprietário dono de 2 unidades**
- **notificacoes:** opcional. Ter uma notificação com `dataRegistro` de mais de 5 dias ajuda a testar o prazo.

> Os IDs de proprietário usados no seed de unidades precisam bater com os IDs do seed de usuários.

---

## 4. Regras de negócio

Todas ficam na camada **Service** do `notificacoes-service`.

### Máquina de estados

```
Notificação:   PENDENTE ──(contestar)──► CONTESTADA ──(aceitar/rejeitar)──► ENCERRADA

Contestação:   AGUARDANDO_ANALISE ──(aceitar)──► ACEITA
                                  └─(rejeitar)─► REJEITADA
```

### RF-A02 — Registrar notificação
1. Consultar a unidade no `unidades-service` (Feign). Se não existir → **404**.
2. Copiar `proprietarioId` e `identificacao` da unidade para a notificação.
3. `status = PENDENTE` e `dataRegistro = agora`.
4. Se o `unidades-service` estiver fora do ar, o fallback retorna **503**. **Nunca** salve a notificação com dados inventados.

### RF-P03 — Contestar
Validar **todas** as condições:
1. A notificação pertence ao proprietário logado (`proprietarioId == X-User-Id`). Senão → **404**.
2. `status == PENDENTE`. Senão → **422**.
3. `agora <= dataRegistro + 5 dias`. Senão → **422** ("prazo expirado").
4. Ainda não existe contestação. Senão → **409**.
5. Salvar a contestação como `AGUARDANDO_ANALISE` e mudar a notificação para `CONTESTADA`, **na mesma transação** (`@Transactional`).

### RF-A05 — Responder contestação
1. Deve existir contestação com status `AGUARDANDO_ANALISE`. Senão → **409**/**422**.
2. **Aceitar:** contestação `ACEITA` e notificação `ENCERRADA`.
3. **Rejeitar:** justificativa **obrigatória** (`@NotBlank`, senão → **400**), contestação `REJEITADA` e notificação `ENCERRADA`.
4. Tudo na mesma transação.

### RF-A03 — Listagem
- Filtros **opcionais** e combináveis: `unidadeId` e `status`.
- Cada item traz o campo `possuiContestacaoAberta` (true quando há contestação `AGUARDANDO_ANALISE`).

### Mapa de erros HTTP

| Situação | Código |
|---|---|
| Credenciais inválidas / token ausente ou inválido | 401 |
| Perfil sem permissão para a rota | 403 |
| Recurso inexistente ou de outro proprietário | 404 |
| Contestação duplicada / contestação já analisada | 409 |
| Prazo expirado / status inválido para a operação | 422 |
| Dados de entrada inválidos | 400 |
| Serviço dependente indisponível (Circuit Breaker) | 503 |

---

## 5. Endpoints

### Rotas públicas no Gateway (`:8080`)

| Método | Rota | Perfil | RF |
|---|---|---|---|
| POST | `/api/auth/login` | público | A01 / P01 |
| GET | `/api/admin/unidades` | ADMIN | apoio ao formulário do A02 |
| POST | `/api/admin/notificacoes` | ADMIN | A02 |
| GET | `/api/admin/notificacoes?unidadeId=&status=` | ADMIN | A03 |
| GET | `/api/admin/notificacoes/{id}` | ADMIN | A04 |
| POST | `/api/admin/notificacoes/{id}/contestacao/aceitar` | ADMIN | A05 |
| POST | `/api/admin/notificacoes/{id}/contestacao/rejeitar` | ADMIN | A05 |
| GET | `/api/proprietario/notificacoes` | PROPRIETARIO | P02 |
| GET | `/api/proprietario/notificacoes/{id}` | PROPRIETARIO | P04 |
| POST | `/api/proprietario/notificacoes/{id}/contestacao` | PROPRIETARIO | P03 |

### Rotas internas (só entre serviços)

| Serviço | Método | Rota | Usado por |
|---|---|---|---|
| unidades-service | GET | `/unidades/{id}` | notificacoes-service (A02) |
| unidades-service | GET | `/unidades` | gateway → admin |

> O proprietário **nunca** envia o próprio ID na requisição. Ele vem do token, repassado pelo Gateway no header `X-User-Id`.

---

## 6. Segurança (JWT)

| Responsabilidade | Onde |
|---|---|
| Verificar e-mail e senha (BCrypt) e **gerar** o JWT | usuarios-service |
| **Validar** o JWT em toda requisição (exceto login) | gateway (filtro global) |
| Restringir rotas por perfil (`/api/admin/**` → ADMIN; `/api/proprietario/**` → PROPRIETARIO) | gateway |
| Repassar a identidade aos serviços via headers `X-User-Id` e `X-User-Role` | gateway |
| Garantir que o proprietário só acessa as próprias notificações | notificacoes-service |

**Conteúdo do token:** `sub` (id do usuário), `role` (perfil), `exp` (expiração).

**Cuidados**
- A chave secreta do JWT é a **mesma** no usuarios-service e no gateway. Ela é passada por **variável de ambiente** e nunca fica fixa no código.
- **Somente o gateway expõe porta** para fora do Docker. Se os serviços ficassem acessíveis, qualquer um poderia forjar o header `X-User-Id`.
- O Spring Cloud Gateway é **reativo (WebFlux)**. O filtro dele é um `GlobalFilter`/`GatewayFilter`, não um `OncePerRequestFilter`.
- O gateway nunca confia em headers `X-User-*` enviados pelo cliente: ele sempre os sobrescreve com os valores extraídos do token.

---

## 7. Passo a passo

> Faça **commit a cada etapa concluída**. Teste cada serviço **fora do Docker** antes de containerizar.

### Etapa 0 — Preparação
- [ ] Instalar Java 17, Docker Desktop, Postman/Insomnia e uma IDE
- [ ] Criar a estrutura de pastas da seção 2
- [ ] Criar o `.gitignore` (`target/`, `build/`, `.idea/`, `*.iml`, `.env`)
- [ ] Criar no Postman uma coleção com os casos da seção 8

### Etapa 1 — Eureka Server
- [ ] Gerar o projeto no Spring Initializr com a dependência **Eureka Server**
- [ ] Habilitar o servidor Eureka e configurar a porta **8761**
- [ ] Configurá-lo para **não se registrar nele mesmo**
- [ ] ✅ Abrir `http://localhost:8761` e ver o painel

### Etapa 2 — unidades-service
- [ ] Gerar o projeto: Web, Data JPA, PostgreSQL, Validation, Eureka Client
- [ ] Configurar a porta **8082** e o nome da aplicação `unidades-service`
- [ ] Criar a entidade `Unidade`, o repository, o DTO, o service e o controller
- [ ] Endpoints `GET /unidades/{id}` e `GET /unidades`
- [ ] Seed das unidades
- [ ] Handler global de erros (404 para unidade inexistente)
- [ ] ✅ Serviço aparece no painel do Eureka e responde no Postman

### Etapa 3 — usuarios-service
- [ ] Gerar o projeto: Web, Data JPA, PostgreSQL, Validation, Eureka Client, Security (só para o BCrypt) + biblioteca JWT
- [ ] Configurar a porta **8081** e o nome `usuarios-service`
- [ ] Criar a entidade `Usuario` e o enum `Perfil`
- [ ] Seed com senhas em BCrypt (dica: um `CommandLineRunner` usando o `PasswordEncoder`)
- [ ] Serviço de token: gerar JWT com `sub`, `role`, `exp`
- [ ] `POST /auth/login` → 200 com token, ou **401** com credenciais inválidas
- [ ] ✅ Login funciona no Postman; conferir o token em jwt.io

### Etapa 4 — notificacoes-service (sem segurança ainda)
- [ ] Gerar o projeto: Web, Data JPA, PostgreSQL, Validation, Eureka Client, OpenFeign, Resilience4j
- [ ] Configurar a porta **8083** e o nome `notificacoes-service`
- [ ] Criar os enums `StatusNotificacao`, `StatusContestacao` e `TipoInfracao`
- [ ] Criar as entidades `Notificacao` e `Contestacao` (relação 1–0..1, unique)
- [ ] Repositories: busca com filtros opcionais e busca por `proprietarioId`
- [ ] Cliente **Feign** para o `unidades-service`
- [ ] Implementar no Service as regras da seção 4 (A02, A03, A04, A05, P02, P03, P04)
- [ ] Controllers de admin e de proprietário, lendo `X-User-Id` do header
- [ ] Exceções próprias + `@RestControllerAdvice` com o mapa de erros
- [ ] ✅ Testar todo o fluxo no Postman, enviando `X-User-Id` manualmente

### Etapa 5 — Circuit Breaker
- [ ] Anotar a chamada Feign ao `unidades-service` com Circuit Breaker
- [ ] Fallback do registro de notificação → **503** com mensagem clara
- [ ] ✅ Derrubar o `unidades-service` e tentar registrar uma notificação: a resposta deve ser 503, não 500

### Etapa 6 — API Gateway
- [ ] Gerar o projeto: **Gateway**, Eureka Client + biblioteca JWT
- [ ] Configurar a porta **8080**
- [ ] Rotas usando `lb://nome-do-servico` (balanceamento via Eureka), conforme a tabela da seção 5
- [ ] Reescrever os caminhos (ex.: `/api/admin/notificacoes/**` → `/admin/notificacoes/**` no serviço)
- [ ] **Filtro global JWT:**
  - [ ] Liberar `/api/auth/login`
  - [ ] Sem token ou token inválido → **401**
  - [ ] Perfil incompatível com a rota → **403**
  - [ ] Injetar `X-User-Id` e `X-User-Role`, sobrescrevendo o que vier do cliente
- [ ] Configurar CORS para a origem do frontend
- [ ] ✅ Todo o fluxo funciona chamando **apenas** `localhost:8080`

### Etapa 7 — Docker
- [ ] Criar um `Dockerfile` (multi-stage) para cada um dos 5 projetos Spring
- [ ] Criar o `docker-compose.yml` com:
  - [ ] 3 containers PostgreSQL (`pg-usuarios`, `pg-unidades`, `pg-notificacoes`), cada um com volume e healthcheck
  - [ ] eureka-server, gateway e os 3 serviços
  - [ ] Rede bridge `multaja-net`
  - [ ] `depends_on` com `condition: service_healthy` para os bancos
  - [ ] Variáveis de ambiente: URL do banco, URL do Eureka e segredo do JWT
  - [ ] Portas expostas: **somente 8080** (e 8761 para debug)
- [ ] Usar **nomes de serviço** nas URLs, nunca `localhost`
- [ ] ✅ `docker compose up --build` sobe tudo e o Postman funciona via `:8080`
- [ ] ✅ `docker stop` no unidades-service: o restante continua funcionando e o registro responde 503

### Etapa 8 — Frontend
- [ ] Tela de login (guardar o token e o perfil; redirecionar conforme o perfil)
- [ ] **Admin:** listagem com filtros, formulário de nova notificação (select de unidades), detalhe com aceitar/rejeitar
- [ ] **Proprietário:** listagem, detalhe com formulário de contestação (botão escondido se fora do prazo ou do status) e resultado da análise
- [ ] Enviar `Authorization: Bearer <token>` em toda requisição
- [ ] Tratar o 401 (voltar ao login) e exibir as mensagens de erro da API
- [ ] ✅ Todos os RFs executáveis pela interface

### Etapa 9 — Entrega
- [ ] Rodar todo o checklist da seção 8
- [ ] Atualizar este README com as instruções de execução e os usuários do seed
- [ ] Exportar a coleção do Postman para o repositório

---

## 8. Checklist de testes

**Autenticação e acesso**
- [ ] Login com senha errada → 401
- [ ] Requisição sem token → 401
- [ ] Token adulterado ou expirado → 401
- [ ] Proprietário chamando `/api/admin/...` → 403
- [ ] Admin chamando `/api/proprietario/...` → 403

**Administrador**
- [ ] Registrar notificação → 201, status PENDENTE
- [ ] Registrar para unidade inexistente → 404
- [ ] Listar sem filtros, só por unidade, só por status e com ambos
- [ ] Detalhe mostra a contestação quando existe
- [ ] Aceitar contestação → ACEITA / ENCERRADA
- [ ] Rejeitar sem justificativa → 400
- [ ] Rejeitar com justificativa → REJEITADA / ENCERRADA
- [ ] Responder uma contestação já analisada → erro

**Proprietário**
- [ ] Lista mostra só as notificações das próprias unidades (testar o proprietário com 2 unidades)
- [ ] Abrir notificação de outro proprietário → 404
- [ ] Contestar notificação PENDENTE dentro do prazo → sucesso; notificação CONTESTADA
- [ ] Contestar pela segunda vez → 409
- [ ] Contestar após 5 dias → 422
- [ ] Contestar notificação ENCERRADA → 422
- [ ] Detalhe mostra o resultado e a justificativa após a análise

**Resiliência**
- [ ] `unidades-service` fora do ar → registro retorna 503; listagens continuam funcionando

---

## 9. Decisões de projeto

| Decisão | Justificativa |
|---|---|
| Notificação e Contestação no **mesmo** serviço | Os RFs A05 e P03 exigem mudar as duas entidades de forma atômica. No mesmo serviço basta `@Transactional`; separadas, exigiriam transação distribuída ou saga. |
| `proprietarioId` copiado para a notificação | Não existe FK entre bancos. A cópia registra o dono no momento da infração e torna a consulta "minhas notificações" local, sem chamar outro serviço. |
| `identificacaoUnidade` copiada para a notificação | A listagem não depende da disponibilidade do unidades-service. |
| JWT validado no Gateway | Ponto único de segurança, conforme a aula 4, evitando repetir a validação em todos os serviços. |
| Fallback de escrita retorna 503 | Em uma operação de cadastro não é seguro "inventar" dados. O plano B correto é falhar rápido e com uma mensagem clara. |
| Notificação inacessível retorna 404 (e não 403) | Não revela ao proprietário que aquele ID existe. |

---

## 10. Dúvidas em aberto

Levar ao estagiário em docência:

- [ ] Os serviços de negócio precisam ser **reativos (WebFlux)** ou Spring MVC é aceito?
- [ ] **Gradle multi-projeto** (`:api`, `:util`) é obrigatório?
- [ ] A divisão em 3 serviços (usuarios, unidades, notificacoes) está adequada?
- [ ] **Config Server** e **Zipkin** são esperados?
- [ ] Notificação PENDENTE com prazo expirado deve virar ENCERRADA automaticamente?
- [ ] O prazo de 5 dias conta em horas exatas (120h) ou até o fim do 5º dia?
- [ ] No aceite da contestação, a justificativa é opcional?
