<#
  Cópia de segurança (backup) do banco do Sistema de Portaria.

  Faz uma cópia completa do banco (pg_dump, formato compactado), confere se o arquivo pode ser lido
  e guarda em DUAS pastas: uma neste computador e outra FORA dele (pen drive, HD externo ou pasta de rede).
  Apaga sozinho as cópias mais antigas que o prazo de guarda.

  Uso (na pasta do sistema, por exemplo C:\Portaria):
    powershell -ExecutionPolicy Bypass -File scripts\backup.ps1 -Destino "E:\BackupPortaria"

  Parâmetros:
    -Destino   pasta fora do computador (obrigatória). Ex.: E:\BackupPortaria ou \\servidor\backup\portaria
    -Local     pasta neste computador (padrão: C:\Portaria-backups)
    -Dias      quantos dias as cópias ficam guardadas (padrão: 30)

  O que NÃO entra na cópia: o arquivo .env (tem a senha do banco). Guarde uma cópia do .env à parte,
  em local seguro da administração. O sistema não guarda fotos nem documentos: tudo está no banco.
#>
param(
    [Parameter(Mandatory = $true)][string]$Destino,
    [string]$Local = "C:\Portaria-backups",
    [int]$Dias = 30,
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
$data = Get-Date -Format "yyyy-MM-dd_HHmm"
$nome = "portaria_$data.dump"
$registro = Join-Path $Local "backup.log"

function Anotar([string]$texto) {
    $linha = "{0}  {1}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"), $texto
    Write-Output $linha
    Add-Content -Path $registro -Value $linha -Encoding UTF8
}

New-Item -ItemType Directory -Force -Path $Local | Out-Null

try {
    # 1. O banco precisa estar ligado
    $estado = docker inspect -f "{{.State.Running}}" $Conteiner 2>$null
    if ($estado -ne "true") { throw "O contêiner $Conteiner não está ligado. Abra o Docker Desktop e confira com 'docker compose ps'." }

    # 2. Cópia feita dentro do contêiner e trazida para cá (evita estragar o arquivo binário no PowerShell)
    docker exec $Conteiner pg_dump -U postgres -d $Banco -Fc -f "/tmp/$nome"
    if ($LASTEXITCODE -ne 0) { throw "pg_dump falhou." }
    docker cp "${Conteiner}:/tmp/$nome" (Join-Path $Local $nome) | Out-Null
    docker exec $Conteiner rm -f "/tmp/$nome" | Out-Null

    # 3. Confere se a cópia pode ser lida (lista o conteúdo sem restaurar)
    docker cp (Join-Path $Local $nome) "${Conteiner}:/tmp/conferir.dump" | Out-Null
    $itens = (docker exec $Conteiner pg_restore --list /tmp/conferir.dump | Select-String "TABLE DATA").Count
    docker exec $Conteiner rm -f /tmp/conferir.dump | Out-Null
    if ($itens -lt 5) { throw "A cópia gerada não tem as tabelas esperadas ($itens encontradas)." }

    # 4. Cópia para fora do computador
    if (-not (Test-Path $Destino)) {
        New-Item -ItemType Directory -Force -Path $Destino -ErrorAction Stop | Out-Null
    }
    Copy-Item (Join-Path $Local $nome) (Join-Path $Destino $nome) -Force

    # 5. Prazo de guarda: apaga as cópias mais antigas que $Dias dias, nas duas pastas
    $limite = (Get-Date).AddDays(-$Dias)
    foreach ($pasta in @($Local, $Destino)) {
        Get-ChildItem -Path $pasta -Filter "portaria_*.dump" |
            Where-Object { $_.LastWriteTime -lt $limite } |
            Remove-Item -Force
    }

    $tamanho = [math]::Round((Get-Item (Join-Path $Local $nome)).Length / 1KB, 1)
    Anotar "OK  $nome ($tamanho KB, $itens tabelas com dados) -> $Local e $Destino"
    exit 0
}
catch {
    Anotar "ERRO  $($_.Exception.Message)"
    exit 1
}
