<#
  Restauração de uma cópia de segurança do Sistema de Portaria.

  Dois modos:

  1) TESTE (recomendado uma vez por mês): restaura a cópia num banco SEPARADO e temporário,
     mostra quantos registros cada tabela tem e apaga o banco de teste. Não mexe no sistema em uso.
       powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Arquivo "E:\BackupPortaria\portaria_2026-11-20_2300.dump" -Teste

  2) DE VERDADE (quando o banco se perdeu ou ao montar o sistema em outro computador):
     SUBSTITUI todos os dados atuais pelos da cópia. Desliga a API durante a restauração.
       powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Arquivo "E:\BackupPortaria\portaria_2026-11-20_2300.dump"
     Rode na pasta do sistema (onde está o docker-compose.yml), com o Docker Desktop aberto.

  3) VOLTA DE VERSÃO (atualização deu errado): restaura a cópia feita ANTES da atualização e deixa
     a API desligada (-NaoLigar), para a versão anterior do código ser ligada em seguida
     (passo a passo no INSTALACAO-LAR.md, seção "Atualizar o sistema").
#>
param(
    [Parameter(Mandatory = $true)][string]$Arquivo,
    [switch]$Teste,
    # Pula a confirmação (só para procedimentos automatizados ou ensaios de recuperação)
    [switch]$SemPerguntar,
    # Não religa a API depois de restaurar (usado para voltar à versão anterior do sistema)
    [switch]$NaoLigar,
    [string]$Conteiner = "portaria-postgres",
    [string]$Banco = "portariadb"
)

$ErrorActionPreference = "Stop"

# O Agendador de Tarefas nem sempre tem o docker no PATH: procura nos locais de instalação do Docker Desktop
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    foreach ($p in @("$env:ProgramFiles\Docker\Docker\resources\bin", "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin")) {
        if (Test-Path (Join-Path $p "docker.exe")) { $env:Path += ";$p"; break }
    }
}

if (-not (Test-Path $Arquivo)) { throw "Arquivo não encontrado: $Arquivo" }
# Caminho completo antes de mudar de pasta (o arquivo pode ter sido informado relativo à pasta atual)
$Arquivo = (Resolve-Path $Arquivo).Path
# Os comandos "docker compose" precisam rodar na pasta do sistema (onde está o docker-compose.yml)
Set-Location (Split-Path -Parent $PSScriptRoot)

$consulta = @"
SELECT 'funcionarios', count(*) FROM tbl_funcionario UNION ALL
SELECT 'moradores', count(*) FROM tbl_morador UNION ALL
SELECT 'visitantes', count(*) FROM tbl_visitante UNION ALL
SELECT 'veiculos', count(*) FROM tbl_veiculo UNION ALL
SELECT 'acessos', count(*) FROM tbl_acesso UNION ALL
SELECT 'versao do banco (Flyway)', max(installed_rank) FROM flyway_schema_history;
"@

if ($Teste) {
    # Banco temporário num contêiner à parte: sem porta aberta, apagado no fim
    $temp = "portaria-teste-restauracao"
    $inicio = Get-Date
    docker rm -f $temp 2>$null | Out-Null
    docker run -d --name $temp -e POSTGRES_PASSWORD=teste-local -e POSTGRES_DB=$Banco postgres:16 | Out-Null
    try {
        for ($i = 0; $i -lt 30; $i++) {
            docker exec $temp pg_isready -U postgres -d $Banco 2>$null | Out-Null
            if ($LASTEXITCODE -eq 0) { break }
            Start-Sleep -Seconds 2
        }
        docker cp $Arquivo "${temp}:/tmp/copia.dump" | Out-Null
        docker exec $temp pg_restore -U postgres -d $Banco --no-owner /tmp/copia.dump
        if ($LASTEXITCODE -ne 0) { throw "pg_restore falhou: a cópia não pôde ser restaurada." }
        Write-Output "Restauração de TESTE concluída em $([math]::Round(((Get-Date) - $inicio).TotalSeconds)) s. Registros na cópia:"
        docker exec $temp psql -U postgres -d $Banco -A -F " : " -t -c $consulta
    }
    finally {
        docker rm -f $temp | Out-Null
    }
    exit 0
}

# ---------- Restauração de verdade ----------
Write-Output "ATENÇÃO: todos os dados atuais do sistema serão substituídos pelos da cópia:"
Write-Output "  $Arquivo"
if (-not $SemPerguntar) {
    $resposta = Read-Host "Digite RESTAURAR para continuar"
    if ($resposta -ne "RESTAURAR") { Write-Output "Cancelado."; exit 1 }
}

docker compose stop frontend backend
docker cp $Arquivo "${Conteiner}:/tmp/copia.dump" | Out-Null
docker exec $Conteiner psql -U postgres -d postgres -c "DROP DATABASE IF EXISTS $Banco WITH (FORCE);"
docker exec $Conteiner psql -U postgres -d postgres -c "CREATE DATABASE $Banco;"
docker exec $Conteiner pg_restore -U postgres -d $Banco --no-owner /tmp/copia.dump
if ($LASTEXITCODE -ne 0) { throw "pg_restore falhou. O sistema continua desligado; procure o responsável técnico." }
docker exec $Conteiner rm -f /tmp/copia.dump | Out-Null
if ($NaoLigar) {
    # Volta de versão: o sistema fica desligado para a versão anterior ser ligada em seguida
    Write-Output "Restauração concluída. API e tela continuam desligadas (-NaoLigar). Registros restaurados:"
    docker exec $Conteiner psql -U postgres -d $Banco -A -F " : " -t -c $consulta
    exit 0
}
docker compose start backend frontend
Write-Output "Restauração concluída. Registros restaurados:"
docker exec $Conteiner psql -U postgres -d $Banco -A -F " : " -t -c $consulta
Write-Output "Aguarde o 'docker compose ps' mostrar o frontend como (healthy) e confira o login."
