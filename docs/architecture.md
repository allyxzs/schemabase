# Arquitetura do SchemaBase

O SchemaBase é organizado em camadas simples para manter o núcleo de domínio independente da interface visual.

## Domínio

`com.schemabase.model` contém as entidades do modelo: `DatabaseSchema`, `Table`, `Column`, `PrimaryKey`, `ForeignKey`, `UniqueConstraint` e `ChangeEvent`.

## Comparação e versionamento

`com.schemabase.comparator` compara esquemas e produz diferenças entre tabelas, colunas criadas e colunas removidas. `com.schemabase.version` registra eventos para o histórico do projeto.

## Geração

`com.schemabase.generator` gera SQL DDL e scripts de migração para PostgreSQL e MySQL. Alterações destrutivas são identificadas antes da geração da migração.

## Diagramas

`com.schemabase.diagram` converte o modelo em uma representação Mermaid ER, útil para documentação e futuras renderizações visuais.

## Interface

`com.schemabase.ui` contém o controlador JavaFX e a primeira tela do editor. O próximo passo natural é transformar cada tabela em um nó editável no canvas, com conexões arrastáveis para relacionamentos.
