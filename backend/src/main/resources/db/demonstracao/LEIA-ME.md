# Dados de demonstração

`V2__dados_iniciais.sql` cria dados fictícios para aula, testes e desenvolvimento
(logins `admin` / `admin123` e `porteiro` / `1234`).

Esta pasta só é lida pelo Flyway no H2 (padrão do desenvolvimento) e no perfil `demonstracao`.
A instalação do Lar usa só o perfil `postgre` e **nunca** recebe estes dados.

Não altere o conteúdo do arquivo: o Flyway confere a soma de verificação das migrações já aplicadas.
