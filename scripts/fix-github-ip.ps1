<#
.SYNOPSIS
    自动挑选可直连的 GitHub IP，写入当前仓库的 git 配置。

.DESCRIPTION
    国内访问 GitHub 常见的两个问题：
      1. DNS 被污染，解析出连不通的 IP；
      2. 部分网络对某些 IP 段的 443 端口有干扰。

    本脚本依次测试候选 IP，挑出延迟最低且能连通的，写入：
        git config http.curloptResolve "github.com:443:<IP>"

    之后 git push / fetch，以及 VSCode 的同步按钮都会走这个 IP，无需代理。

.EXAMPLE
    在项目根目录执行：
        .\scripts\fix-github-ip.ps1
#>

param(
    [int]$TimeoutMs = 3000
)

$ErrorActionPreference = 'Stop'

# 切到项目根目录（scripts 的上一级）
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

$listFile = Join-Path $repoRoot '.git\github-ips.txt'

# 候选 IP：优先读 .git\github-ips.txt，没有就用内置列表
$fallback = @(
    '20.205.243.166', '20.27.177.113', '140.82.112.3',
    '140.82.114.4', '140.82.116.3', '140.82.121.4'
)
$candidates = @()
if (Test-Path $listFile) {
    $candidates = @(Get-Content $listFile |
        ForEach-Object { $_.Trim() } |
        Where-Object { $_ -and -not $_.StartsWith('#') })
}
if ($candidates.Count -eq 0) { $candidates = $fallback }

Write-Host "测试 $($candidates.Count) 个候选 IP ..." -ForegroundColor Cyan

$best = $null
$bestMs = [int]::MaxValue

foreach ($ip in $candidates) {
    $client = $null
    try {
        $client = [System.Net.Sockets.TcpClient]::new()
        $sw = [System.Diagnostics.Stopwatch]::StartNew()
        $task = $client.ConnectAsync($ip, 443)
        if (-not $task.Wait($TimeoutMs)) {
            Write-Host ("  {0,-16} 超时" -f $ip) -ForegroundColor DarkGray
            continue
        }

        # 光 TCP 能连不够，还要确认 TLS 握手能完成（有些 IP 只建了连接就被重置）
        $ssl = [System.Net.Security.SslStream]::new($client.GetStream())
        $sslOk = $false
        try {
            $sslTask = $ssl.AuthenticateAsClientAsync('github.com')
            if ($sslTask.Wait($TimeoutMs)) { $sslOk = $true }
        } finally {
            $ssl.Dispose()
        }

        $sw.Stop()
        if (-not $sslOk) {
            Write-Host ("  {0,-16} TLS 握手失败" -f $ip) -ForegroundColor DarkGray
            continue
        }

        $ms = [int]$sw.ElapsedMilliseconds
        Write-Host ("  {0,-16} 可用  {1}ms" -f $ip, $ms) -ForegroundColor Green
        if ($ms -lt $bestMs) {
            $bestMs = $ms
            $best = $ip
        }
    } catch {
        Write-Host ("  {0,-16} 失败" -f $ip) -ForegroundColor DarkGray
    } finally {
        if ($client) { $client.Close() }
    }
}

if (-not $best) {
    Write-Host ""
    Write-Host "所有候选 IP 都连不通。" -ForegroundColor Red
    Write-Host "建议：" -ForegroundColor Yellow
    Write-Host "  1. 先确认网络本身正常（能否打开其他网站）；"
    Write-Host "  2. 临时开代理，等网络恢复后再跑一次本脚本；"
    Write-Host "  3. 或访问 https://api.github.com/meta 查看 git 相关 IP，手动更新 .git\github-ips.txt"
    exit 1
}

# 只写仓库级配置，不影响其他项目
git config http.curloptResolve "github.com:443:$best"
# HTTP/2 在部分网络下会被中途重置，固定用 HTTP/1.1 更稳定
git config http.version HTTP/1.1

Write-Host ""
Write-Host "已选用 $best（${bestMs}ms）" -ForegroundColor Cyan
Write-Host "配置项：" -ForegroundColor DarkGray
Write-Host "  http.curloptResolve = github.com:443:$best" -ForegroundColor DarkGray
Write-Host "  http.version        = HTTP/1.1" -ForegroundColor DarkGray
Write-Host "现在 git push 和 VSCode 同步都可以直连，不需要代理。" -ForegroundColor Green