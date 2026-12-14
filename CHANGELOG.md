# Changelog

Todas as alterações relevantes do SchemaBase são registradas aqui.
O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/)
e o versionamento é o [SemVer](https://semver.org/lang/pt-BR/).

## [1.1.0] - 2026-12-14

### Adicionado
- Importação de DDL com JSQLParser (`CREATE TABLE`, `CREATE INDEX`,
  `ALTER TABLE ADD` coluna/chave estrangeira), com avisos para comandos
  não importados.
- Salvar/abrir projeto em JSON próprio e versionado; exportar SQL e a
  planta HTML autossuficiente (diagrama desenhado, SQL, Mermaid e
  validação, sem recursos externos).
- CLI sem janela: `demo`, `ddl`, `er`, `html`, `validate`, `migrate` e
  `import`, para PostgreSQL e MySQL.
- Validador de esquema (duplicidades, referências quebradas, `SET NULL`
  em coluna `NOT NULL`, auto-incremento inválido, entre outros).
- Índices no modelo, com geração, comparação, migração e importação.
- Comparação completa: colunas alteradas (tipo, nulidade, default,
  comprimento, precisão/escala), chave primária, restrições únicas,
  chaves estrangeiras e índices; resumo legível das diferenças.
- Editor de tabelas funcional na janela (renomear, adicionar/remover
  colunas), seletor de dialeto, aba de validação e migração a partir da
  base (último abrir/salvar).
- Suíte de testes JUnit e `make verify`; CI pronta em `ci.yml` do
  repositório de trabalho (`.github/workflows/ci.yml`).

### Corrigido
- A remoção da vírgula final apagava a vírgula dentro de
  `DEFAULT 'a,b'` e o separador entre colunas quando não havia chave
  primária — o SQL saía inválido ou corrompido.
- Migração de tabelas novas não emitia as chaves estrangeiras delas.
- Coluna alterada (tipo/comprimento/nulidade) era invisível para o
  comparador e para a migração.
- `ADD COLUMN` perdia `NOT NULL` e `DEFAULT`; `DROP TABLE` usava
  `CASCADE` também no MySQL (inválido) e sem qualificar o schema.
- Diagrama Mermaid invertia a relação (`POSTS ||--o{ USERS`), emitia
  `NOT NULL` fora da sintaxe e não marcava PK/FK/UK.
- `DECIMAL(10,2)` perdia precisão/escala; `VARCHAR` sem comprimento,
  `UUID`/`BOOLEAN`/`BLOB` no MySQL e palavras reservadas quebravam o DDL.
  Identificadores agora são sempre citados.
- Tabela vazia e duas chaves primárias geravam SQL inválido em silêncio;
  agora são recusadas com mensagem clara (e apontadas pelo validador).
- Identidade da tabela ignorava o schema; `equals`/`hashCode` ignoravam
  o conteúdo; listas internas eram mutáveis por fora.
- Histórico exportado tinha nome fixo "SchemaBase" e omitia o usuário.
- Na janela: "Salvar" dizia que salvou sem salvar, "Abrir" era um aviso,
  o editor de tabelas nunca aparecia e o botão de adicionar coluna não
  fazia nada; nome com espaços furava a checagem de tabela duplicada.

### Alterado
- Dependências: JavaFX 21.0.7, JSQLParser 5.3 (agora usado de verdade) e
  JUnit 5.13.4; removidos os drivers JDBC de PostgreSQL/SQLite, que não
  eram usados.
- Cabeçalho da migração sem carimbo de tempo: o mesmo par de esquemas
  gera o mesmo script.

## [1.0.0] - 2026-12-12

- Primeira versão: modelo de domínio, DDL para PostgreSQL/MySQL,
  comparação básica, histórico de eventos, diagrama Mermaid e a janela
  JavaFX inicial.
