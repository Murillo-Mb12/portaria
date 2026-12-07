<#
  Agenda a cópia de segurança automática no Agendador de Tarefas do Windows.

  Uso (uma vez só, na pasta do sistema):
    powershell -ExecutionPolicy Bypass -File scripts\agendar-backup.ps1 -Destino "E:\BackupPortaria" -Hora "23:00"

  A tarefa "Portaria - backup diario" roda todo dia no horário escolhido. Se o computador estiver
  desligado nesse horário, roda assim que ele for ligado. O resultado de cada execução fica em
  C:\Portaria-backups\backup.log (linhas "OK" ou "ERRO").
  Para conferir: Agendador de Tarefas -> Biblioteca -> "Portaria - backup diario" -> Histórico.
  Para remover:  Unregister-ScheduledTask -TaskName "Portaria - backup diario"
#>
param(
    [Parameter(Mandatory = $true)][string]$Destino,
    [string]$Hora = "23:00",
    [int]$Dias = 30
)

$ErrorActionPreference = "Stop"
$script = Join-Path $PSScriptRoot "backup.ps1"
$argumentos = "-NoProfile -ExecutionPolicy Bypass -File `"$script`" -Destino `"$Destino`" -Dias $Dias"

$acao = New-ScheduledTaskAction -Execute "powershell.exe" -Argument $argumentos
$quando = New-ScheduledTaskTrigger -Daily -At $Hora
$config = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 30)

Register-ScheduledTask -TaskName "Portaria - backup diario" -Action $acao -Trigger $quando -Settings $config `
    -Description "Cópia de segurança do banco do Sistema de Portaria (scripts\backup.ps1)" -Force | Out-Null

Write-Output "Tarefa agendada: todo dia às $Hora, cópia para $Destino (guardadas por $Dias dias)."
