# SchemaBase

> Um ambiente visual para projetar bancos de dados, entender relacionamentos e gerar migrações com segurança.

<div align="center">

![SchemaBase preview](https://dummyimage.com/1200x620/111827/93c5fd.png&text=SchemaBase+%7C+Visual+Database+Designer)

**Projete. Compare. Migre. Documente.**

</div>

## Visão geral

O SchemaBase nasceu para reduzir o trabalho manual envolvido na criação e manutenção de estruturas de banco de dados. A ideia é transformar tabelas, colunas e relacionamentos em um modelo visual compreensível, mantendo o SQL e o histórico de alterações sempre próximos do desenho do esquema.

A primeira versão já traz um núcleo de domínio em Java, geração de DDL para PostgreSQL e MySQL, comparação de esquemas, detecção de alterações destrutivas, histórico de eventos e geração de diagramas ER em Mermaid. A interface JavaFX apresenta um espaço inicial para explorar tabelas, SQL gerado, diagrama e histórico.

## O que está incluído

| Área | Recursos |
| --- | --- |
| Editor | Estrutura inicial para edição visual de tabelas e colunas |
| Relacionamentos | Modelo de chaves estrangeiras com ações `ON DELETE` e `ON UPDATE` |
| SQL | DDL para PostgreSQL e MySQL, incluindo tipos auto-incrementais |
| Migrações | Comparação de esquemas, criação de tabelas e alterações de colunas |
| Segurança | Identificação de `DROP TABLE` e `DROP COLUMN` como alterações destrutivas |
| Documentação | Exportação de diagrama ER em Mermaid |
| Histórico | Registro de eventos de alteração do esquema |

## Interface

A tela inicial foi pensada como um workbench: árvore do esquema à esquerda, área de edição no centro e painéis de SQL, diagrama ER e histórico à direita.

![Workbench](https://dummyimage.com/1200x620/f8fafc/334155.png&text=Workbench+%7C+Tabelas%2C+SQL%2C+ER+e+Hist%C3%B3rico)

> As imagens acima são placeholders visuais da documentação inicial. A interface JavaFX real evoluirá para um canvas com tabelas arrastáveis e conexões editáveis.

## Stack

- Java 17
- JavaFX 21
- JSQLParser 4.9
- PostgreSQL JDBC
- SQLite JDBC
- Maven

## Executar localmente

Com Java 17+ e Maven instalados, execute:

```bash
mvn clean javafx:run
```

## Estrutura do projeto

```text
SchemaBase/
├── pom.xml
├── module-info.java
├── README.md
├── docs/
│   └── architecture.md
└── src/main/
    ├── java/com/schemabase/
    │   ├── App.java
    │   ├── comparator/
    │   ├── diagram/
    │   ├── generator/
    │   ├── model/
    │   ├── ui/
    │   └── version/
    └── resources/
        └── main.fxml
```

## Próxima evolução

A base está pronta para a próxima etapa do produto: canvas visual com zoom e pan, drag-and-drop de tabelas, edição inline de colunas, criação de relacionamentos com o mouse, persistência do projeto em SQLite e importação de DDL usando JSQLParser.

## Licença

MIT — veja o arquivo `LICENSE`.
