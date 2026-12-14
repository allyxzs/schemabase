# SchemaBase

> A planta do seu banco de dados: projete tabelas, compare esquemas, gere migrações com os riscos na mesa e documente com diagramas.

<div align="center">

![Java 17+](https://img.shields.io/badge/Java-17%2B-0b2a4a?style=flat-square&logo=openjdk&logoColor=white)
![JavaFX 21](https://img.shields.io/badge/JavaFX-21-2c587f?style=flat-square)
![Maven](https://img.shields.io/badge/Maven-build-f5b942?style=flat-square&logo=apachemaven&logoColor=black)
![PostgreSQL e MySQL](https://img.shields.io/badge/PostgreSQL%20%7C%20MySQL-DDL-7ee2b8?style=flat-square)
![Versão 1.1.0](https://img.shields.io/badge/vers%C3%A3o-1.1.0-f5b942?style=flat-square)
![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-2c587f?style=flat-square)

![Planta do esquema de demonstração](docs/assets/cover.png)

**Projete. Compare. Migre. Documente.**

</div>

## Visão geral

O SchemaBase transforma tabelas, colunas e relacionamentos em um modelo
visual compreensível — e mantém o SQL, a migração e a documentação
sempre colados no desenho. Você pode começar do zero na janela JavaFX,
**importar o DDL que já existe**, salvar o projeto em JSON e gerar:

- **DDL** para PostgreSQL e MySQL, com identificadores sempre citados
  (palavra reservada e espaço no nome não quebram o script);
- **migração** entre dois esquemas, em ordem segura de aplicação e com
  as alterações destrutivas/arriscadas listadas no topo;
- **diagrama ER** em Mermaid e a **planta HTML** autossuficiente
  (tabelas desenhadas sobre papel quadriculado, ligações das chaves
  estrangeiras, SQL e validação — um arquivo só, sem recursos externos);
- **validação** do esquema antes de gerar qualquer SQL: duplicidades,
  referências quebradas, `SET NULL` em coluna `NOT NULL` e afins.

## A planta

![Diagrama da livraria de demonstração](docs/assets/diagrama.png)

A demonstração embutida é o esquema de uma livraria (autores, livros,
clientes, pedidos e itens). A busca da planta destaca tabelas e colunas
pelo nome.

![SQL gerado e validação na planta](docs/assets/sql.png)

## Migração com os riscos na mesa

Comparar a versão anterior da livraria com a atual gera um script que
começa avisando o que pode doer — e só depois executa, nesta ordem:
remove chaves estrangeiras, remove tabelas, cria tabelas novas, altera
colunas e restrições e adiciona as chaves estrangeiras (inclusive as
das tabelas recém-criadas).

```sql
-- ATENÇÃO: alterações destrutivas ou arriscadas:
--   * Remover a tabela public.catalogo_legado apaga todos os dados dela.

-- DROP TABLE (destrutivo!)
DROP TABLE IF EXISTS "public"."catalogo_legado";

-- ALTER TABLE public.livros
ALTER TABLE "public"."livros" ADD COLUMN "estoque" INTEGER NOT NULL DEFAULT 0;
-- Coluna alterada: titulo (comprimento 80 → 200)
ALTER TABLE "public"."livros" ALTER COLUMN "titulo" TYPE VARCHAR(200);
```

![Sessão da CLI gerando DDL e migração](docs/assets/terminal.png)

## Uso

Requer Java 17+ e Maven.

```bash
# Janela visual
mvn javafx:run

# CLI (sem janela)
mvn -q compile
java --module-path "$(find ~/.m2/repository/org/openjfx ~/.m2/repository/com/github/jsqlparser -name '*.jar' | tr '\n' ':')target/classes" \
  -m com.schemabase/com.schemabase.Launcher demo --out planta.html
```

Comandos da CLI (arquivos `.sql` de DDL ou `.json` de projeto salvo):

| Comando | O que faz |
| --- | --- |
| `demo [--dialect mysql] [--out planta.html]` | DDL + migração da livraria de demonstração |
| `ddl <arquivo> [--dialect ...]` | Gera o `CREATE TABLE`/índices/FKs |
| `migrate <origem> <destino>` | Gera a migração entre dois esquemas |
| `er <arquivo>` | Diagrama ER em Mermaid |
| `html <arquivo> [--out planta.html]` | Planta HTML autossuficiente |
| `validate <arquivo>` | Lista erros e avisos (código de saída 1 se houver erro) |
| `import <arquivo.sql> [--out projeto.json]` | Importa DDL e salva como projeto |

Na janela: árvore do esquema à esquerda, editor de tabelas no centro
(renomear, adicionar/remover colunas) e prévias de SQL, Mermaid,
validação e histórico à direita. **Abrir/salvar define a base** da
migração: edite à vontade e gere o script do que mudou desde a base.

![Demonstração](docs/assets/demo.gif)

## O que está incluído

| Área | Recursos |
| --- | --- |
| Editor | Tabelas e colunas com tipo, comprimento/precisão, nulidade, default e auto-incremento |
| Relacionamentos | Chaves estrangeiras com `ON DELETE`/`ON UPDATE`, PK, UNIQUE e índices |
| SQL | DDL PostgreSQL e MySQL com tipos mapeados (`SERIAL`, `UUID`→`CHAR(36)` no MySQL…) |
| Migrações | Criação/remoção/alteração de tabelas e colunas, PK/UNIQUE/FK/índices, riscos listados |
| Segurança | Validador de esquema; destrutivo nunca vem com `CASCADE` surpresa |
| Documentação | Mermaid ER com cardinalidade e planta HTML autossuficiente |
| Importação | DDL existente via JSQLParser, com avisos do que não foi importado |
| Histórico | Eventos de alteração com usuário e data |

## Stack

- Java 17 (compila e roda também no 21)
- JavaFX 21.0.7
- JSQLParser 5.3 (importação de DDL)
- JUnit 5.13.4 (48 testes)
- Maven

## Verificação

```bash
make verify   # mvn test + smoke da CLI demo
```

## Limites honestos

- Chave estrangeira composta é importada só pela primeira coluna (com
  aviso); o modelo guarda uma coluna por chave.
- Renomear tabela ou coluna aparece na migração como remoção + criação
  (destrutivo) — não há detecção de renomeação.
- O valor `DEFAULT` é emitido como foi escrito: é SQL do autor do
  esquema (ex.: `'ativo'`, `0`, `now()`).
- A importação cobre `CREATE TABLE`, `CREATE INDEX` e `ALTER TABLE ADD`;
  outros comandos são ignorados com aviso. `CHECK`, triggers e views
  ainda não fazem parte do modelo.
- Não há conexão com banco ao vivo: o SchemaBase projeta e gera scripts,
  quem aplica é você (ou sua ferramenta de migração).
- A planta HTML posiciona as tabelas em grade; em esquemas muito
  grandes, as ligações podem cruzar — a busca ajuda a localizar.

## Estrutura do projeto

```text
schemabase/
├── pom.xml
├── Makefile
├── CHANGELOG.md
├── docs/
│   ├── architecture.md
│   └── assets/            # capturas reais (cover, demo.gif, prints)
└── src/
    ├── main/java/com/schemabase/
    │   ├── App.java       # janela JavaFX ou CLI, conforme os argumentos
    │   ├── model/         # domínio
    │   ├── validation/    # validador de esquema
    │   ├── comparator/    # diferenças entre esquemas
    │   ├── generator/     # DDL e migrações
    │   ├── diagram/       # Mermaid + planta HTML
    │   ├── io/            # projeto JSON + importação de DDL
    │   ├── cli/           # CLI e esquema de demonstração
    │   ├── ui/            # janela JavaFX
    │   └── version/       # histórico de alterações
    └── test/java/com/schemabase/   # 48 testes JUnit
```

## Licença

MIT — veja o arquivo `LICENSE`.
