-- O cadastro de projetos passa a ser feito pelo técnico. A importação CSV do webapp localiza o projeto
-- pelo nome, então dois projetos que só diferem em maiúsculas ou espaços nas pontas são o mesmo projeto.
CREATE UNIQUE INDEX project_name_unique_idx ON project (lower(trim(name)));
