$ErrorActionPreference = 'Stop'
$OutputEncoding = [System.Text.Encoding]::UTF8

$src = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\src'))

$robocode = 'C:\robocode'
$destino = Join-Path $robocode 'robots'
$libs = Join-Path $robocode 'libs'
$robocodeJar = Join-Path $libs 'robocode.jar'

Write-Host 'Compilacao de robos do Robocode' -ForegroundColor Cyan
Write-Host "Fontes:     $src"
Write-Host "Destino:    $destino"
Write-Host "Biblioteca: $robocodeJar"
Write-Host ''

if (-not (Test-Path -LiteralPath $src -PathType Container)) {
    throw "A pasta de fontes nao foi encontrada: $src"
}

if (-not (Test-Path -LiteralPath $destino -PathType Container)) {
    throw "A pasta robots nao foi encontrada: $destino"
}

if (-not (Test-Path -LiteralPath $robocodeJar -PathType Leaf)) {
    throw "A biblioteca robocode.jar nao foi encontrada: $robocodeJar"
}

$arquivosJava = @(
    Get-ChildItem -LiteralPath $src -Filter '*.java' -File -Recurse |
        Select-Object -ExpandProperty FullName
)

if ($arquivosJava.Count -eq 0) {
    throw "Nenhum arquivo Java foi encontrado em: $src"
}

Write-Host "Arquivos Java encontrados: $($arquivosJava.Count)"
Write-Host 'Compilando...' -ForegroundColor Yellow

$inicioCompilacao = Get-Date

$argumentosJavac = @(
    '-encoding',
    'UTF-8',
    '-cp',
    $robocodeJar,
    '-d',
    $destino
)

$argumentosJavac += $arquivosJava

& javac $argumentosJavac

if ($LASTEXITCODE -ne 0) {
    throw "A compilacao terminou com o codigo de erro $LASTEXITCODE."
}

Write-Host 'Copiando os arquivos-fonte...' -ForegroundColor Yellow

Copy-Item -Path (Join-Path $src '*') -Destination $destino -Recurse -Force

Write-Host ''
Write-Host 'Compilacao e implantacao concluidas.' -ForegroundColor Green
Write-Host "Arquivos enviados para: $destino" -ForegroundColor Green
Write-Host ''

Write-Host 'Calculando o code size...' -ForegroundColor Cyan

$codesizeJar = Get-ChildItem -LiteralPath $libs -Filter '*codesize*.jar' -File |
    Select-Object -First 1

if ($null -eq $codesizeJar) {
    Write-Warning "Nenhum arquivo codesize foi encontrado em: $libs"
    exit 0
}

$bcelJar = Get-ChildItem -LiteralPath $libs -Filter '*bcel*.jar' -File |
    Select-Object -First 1

if ($null -eq $bcelJar) {
    Write-Warning "A biblioteca Apache BCEL nao foi encontrada em: $libs"
    exit 0
}

Write-Host "Codesize: $($codesizeJar.FullName)" -ForegroundColor DarkGray
Write-Host "BCEL:     $($bcelJar.FullName)" -ForegroundColor DarkGray

$classPathCodesize = "$libs\*"

$classesGeradas = @(
    Get-ChildItem -LiteralPath $destino -Filter '*.class' -File -Recurse |
        Where-Object {
            $_.LastWriteTime -ge $inicioCompilacao
        }
)

if ($classesGeradas.Count -eq 0) {
    Write-Warning 'Nenhuma classe gerada nesta compilacao foi localizada.'
    exit 0
}

$resultados = @()

foreach ($classe in $classesGeradas) {
    Write-Host ''
    Write-Host "Classe: $($classe.FullName)" -ForegroundColor White

    $saidaCodesize = @(
        & java -cp $classPathCodesize codesize.Codesize $classe.FullName 2>&1
    )

    if ($LASTEXITCODE -ne 0) {
        foreach ($linhaErro in $saidaCodesize) {
            Write-Host $linhaErro -ForegroundColor Red
        }

        Write-Warning "Nao foi possivel calcular o code size de: $($classe.Name)"
        continue
    }

    foreach ($linha in $saidaCodesize) {
        Write-Host $linha
    }

    $textoCodesize = $saidaCodesize -join ' '    
    $numerosEncontrados = [System.Text.RegularExpressions.Regex]::Matches($textoCodesize, '\d+')


    if ($numerosEncontrados.Count -eq 0) {
        Write-Warning "Nao foi possivel identificar o valor do code size de: $($classe.Name)"
        continue
    }

    $codeSize = [int]$numerosEncontrados[$numerosEncontrados.Count - 1].Value

    if ($codeSize -le 249) {
        $categoria = 'NanoBot'
        $corCategoria = 'Green'
    }
    elseif ($codeSize -le 749) {
        $categoria = 'MicroBot'
        $corCategoria = 'Cyan'
    }
    elseif ($codeSize -le 1499) {
        $categoria = 'MiniBot'
        $corCategoria = 'Yellow'
    }
    else {
        $categoria = 'General'
        $corCategoria = 'Magenta'
    }

    $resultado = New-Object PSObject -Property @{
        Classe = $classe.Name
        CodeSize = $codeSize
        Categoria = $categoria
        Cor = $corCategoria
    }

    $resultados += $resultado
}

Write-Host ''
Write-Host '========================================' -ForegroundColor White
Write-Host 'RESULTADO DA CLASSIFICACAO' -ForegroundColor White
Write-Host '========================================' -ForegroundColor White

if ($resultados.Count -eq 0) {
    Write-Warning 'Nenhum robo pode ser classificado.'
    exit 0
}

foreach ($resultado in $resultados) {
    Write-Host ''
    Write-Host "Robo:      $($resultado.Classe)" -ForegroundColor White
    Write-Host "Code size: $($resultado.CodeSize) bytes" -ForegroundColor White
    Write-Host "Categoria: $($resultado.Categoria)" -ForegroundColor $resultado.Cor
}

Write-Host ''
Write-Host 'Limites das categorias:' -ForegroundColor DarkGray
Write-Host 'NanoBot:  ate 249 bytes' -ForegroundColor DarkGray
Write-Host 'MicroBot: de 250 a 749 bytes' -ForegroundColor DarkGray
Write-Host 'MiniBot:  de 750 a 1499 bytes' -ForegroundColor DarkGray
Write-Host 'General:  1500 bytes ou mais' -ForegroundColor DarkGray
Write-Host '========================================' -ForegroundColor White