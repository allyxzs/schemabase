# Arquitetura do SchemaBase

O SchemaBase é organizado em camadas simples para manter o núcleo de
domínio independente da interface visual. A janela JavaFX e a CLI são
apenas duas portas de entrada para o mesmo núcleo.

## Domínio

`com.schemabase.model` contém as entidades do modelo: `DatabaseSchema`,
`Table`, `Column`, `PrimaryKey`, `ForeignKey`, `UniqueConstraint`,
`Index` e `ChangeEvent`. Nomes e tipos vazios, comprimento/precisão
inválidos são recusados na construção; as listas internas só mudam pelos
métodos `add*`/`remove*`, e `copy()` cria instantâneos independentes
(usados como base da migração).

## Validação

`com.schemabase.validation.SchemaValidator` confere a coerência do
esquema antes de gerar SQL: duplicidades, tabela vazia, mais de uma
chave primária, referências a colunas/tabelas inexistentes, `SET NULL`
em coluna `NOT NULL`, auto-incremento em tipo não inteiro, entre outros.
Erros e avisos são devolvidos como lista legível em pt-BR.

## Comparação e versionamento

`com.schemabase.comparator` compara esquemas (identidade = schema +
nome) e produz diferenças de tabelas, colunas criadas/removidas/
**alteradas**, chave primária, restrições únicas, chaves estrangeiras e
índices, com resumo legível. Renomear tabela ou coluna aparece como
remoção + criação. `com.schemabase.version` registra eventos para o
histórico do projeto.

## Geração

`com.schemabase.generator` gera DDL e migrações para PostgreSQL e
MySQL, sempre com identificadores citados. A migração segue uma ordem
segura (remove FKs, remove tabelas, cria tabelas, altera colunas e
restrições, adiciona FKs) e lista as alterações destrutivas ou
arriscadas no topo do script. O valor `DEFAULT` é emitido como foi
escrito — é SQL do autor do esquema.

## Diagramas

`com.schemabase.diagram` gera o ER em Mermaid (relação da tabela
referenciada para a que referencia, com cardinalidade) e a **planta
HTML**: página única e autossuficiente com as tabelas desenhadas sobre
papel quadriculado, ligações das chaves estrangeiras, SQL, Mermaid e
validação.

## Entrada e saída

`com.schemabase.io` salva/carrega o projeto em JSON próprio e
versionado (`SchemaJson`, sem dependências) e importa DDL existente com
o JSQLParser (`DdlImporter`): `CREATE TABLE`, `CREATE INDEX` e
`ALTER TABLE ADD`. Comandos fora desse conjunto viram avisos.

## Interface e CLI

`com.schemabase.ui` é a janela JavaFX (árvore, editor de tabelas,
prévias de SQL/Mermaid/validação/histórico). `com.schemabase.cli`
oferece os mesmos recursos sem janela: `demo`, `ddl`, `er`, `html`,
`validate`, `migrate` e `import` sobre arquivos `.sql` ou `.json`.
