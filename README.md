# auth

API REST em Spring Boot 4 com autenticação e autorização baseadas em JWT, usando Spring Security, PostgreSQL e Flyway. O projeto expõe endpoints de registro e login, além de um recurso de produtos protegido por perfis de acesso.

## Stack

- **Java 25** + **Spring Boot 4.0.5**
- **Spring Web** — API REST
- **Spring Security** — autenticação stateless
- **Spring Data JPA** + **PostgreSQL 17** — persistência
- **Flyway** — migrações de banco
- **Bean Validation** — validação de DTOs
- **java-jwt (Auth0)** — geração/validação de tokens
- **Lombok** — redução de boilerplate
- **Docker Compose** — provisionamento do banco

## Arquitetura

```
src/main/java/com/jorge79/auth
├── AuthApplication.java            # bootstrap Spring Boot
├── controllers/
│   ├── AuthenticationController    # POST /auth/login, /auth/register
│   └── ProductController           # GET/POST /product
├── domain/
│   ├── user/                       # User (UserDetails), UserRole, DTOs
│   └── product/                    # Product e DTOs
├── repositories/                   # UserRepository, ProductRepository
├── services/
│   └── AuthorizationService        # implementa UserDetailsService
└── infra/security/
    ├── SecurityConfigurations      # SecurityFilterChain + beans
    ├── SecurityFilter              # OncePerRequestFilter que valida o JWT
    └── TokenService                # cria e valida tokens JWT (HMAC256)
```

Fluxo de autenticação:

1. `POST /auth/register` cria um usuário com senha criptografada por BCrypt.
2. `POST /auth/login` autentica via `AuthenticationManager` e devolve um JWT assinado com HMAC256, issuer `auth-api` e validade de 2 horas.
3. Requisições subsequentes passam pelo `SecurityFilter`, que extrai o token do header `Authorization: Bearer <token>`, valida via `TokenService` e popula o `SecurityContext`.
4. `SecurityConfigurations` mantém a sessão stateless, libera os endpoints de login/register e restringe `POST /product` ao perfil `ADMIN`.

## Endpoints

| Método | Rota             | Acesso         | Body                                     |
| ------ | ---------------- | -------------- | ---------------------------------------- |
| POST   | `/auth/register` | público        | `{ "login", "password", "role" }`        |
| POST   | `/auth/login`    | público        | `{ "login", "password" }` → `{ token }`  |
| GET    | `/product`       | autenticado    | —                                        |
| POST   | `/product`       | `ROLE_ADMIN`   | `{ "name", "price" }`                    |

`role` aceita `ADMIN` ou `USER`. Usuários `ADMIN` recebem ambas as authorities `ROLE_ADMIN` e `ROLE_USER`.

## Banco de dados

Migrações Flyway em `src/main/resources/db/migration`:

- `V1__create-table.sql` — tabela `users` (id, login, password, role).
- `V2__create-product-table.sql` — tabela `product` (id, name, price).

`spring.jpa.hibernate.ddl-auto=validate`, ou seja, o schema é gerenciado exclusivamente pelo Flyway.

## Executando

### Pré-requisitos

- JDK 25
- Docker / Docker Compose
- Maven Wrapper (incluso)

### Subir o PostgreSQL

```bash
docker compose up -d
```

O container `auth-postgres` sobe na porta `5432` com banco `auth_db` e credenciais `postgres` / `postgres`.

### Configurar variáveis de ambiente

Copie o template e preencha com um segredo forte:

```bash
cp .env.example .env
# gere um segredo forte:
openssl rand -base64 48
```

| Variável     | Obrigatória | Descrição                                            |
| ------------ | ----------- | ---------------------------------------------------- |
| `JWT_SECRET` | sim         | Segredo HMAC256 para assinar/validar os JWTs (≥ 32 bytes). |

### Rodar a aplicação

```bash
./mvnw spring-boot:run
```

A aplicação sobe em `http://localhost:8080`.

## Exemplos de uso

Registrar um admin:

```bash
curl -X POST http://localhost:8080/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"login":"admin","password":"123456","role":"ADMIN"}'
```

Obter o token:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"login":"admin","password":"123456"}'
```

Criar um produto (apenas ADMIN):

```bash
curl -X POST http://localhost:8080/product \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer <TOKEN>" \
  -d '{"name":"Teclado","price":250}'
```

Listar produtos:

```bash
curl http://localhost:8080/product -H "Authorization: Bearer <TOKEN>"
```