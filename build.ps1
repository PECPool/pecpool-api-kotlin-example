param(
    [ValidateSet("all", "compile", "test", "jar", "clean")]
    [string]$Action = "all"
)

$ErrorActionPreference = "Stop"
$MainJar = "build/pecpool-api-kotlin-example.jar"
$TestJar = "build/pecpool-api-kotlin-example-tests.jar"

function Assert-Toolchain {
    $CompilerVersion = (& kotlinc -version 2>&1 | Out-String)
    if ($LASTEXITCODE -ne 0 -or $CompilerVersion -notmatch "kotlinc-jvm 2\.4\.10 ") {
        throw "Kotlin compiler 2.4.10 is required."
    }
    $JavaVersion = (& java -version 2>&1 | Out-String)
    if ($LASTEXITCODE -ne 0 -or $JavaVersion -notmatch 'version "([0-9]+)\.') {
        throw "JDK 17 or newer is required."
    }
    if ([int]$Matches[1] -lt 17) {
        throw "JDK 17 or newer is required."
    }
}

function Remove-BuildOutput {
    if (Test-Path "build") {
        Remove-Item -Recurse -Force "build"
    }
}

function Compile-Main {
    New-Item -ItemType Directory -Force "build" | Out-Null
    & kotlinc "@main-sources.txt" `
        -Werror -progressive -language-version 2.4 -api-version 2.4 `
        -Xjdk-release=17 -include-runtime -d $MainJar
    if ($LASTEXITCODE -ne 0) { throw "Main compilation failed." }
}

function Compile-Tests {
    & kotlinc "@test-sources.txt" `
        -Werror -progressive -language-version 2.4 -api-version 2.4 `
        -Xjdk-release=17 -classpath $MainJar `
        "-Xfriend-paths=$MainJar" -d $TestJar
    if ($LASTEXITCODE -ne 0) { throw "Test compilation failed." }
}

function Invoke-Tests {
    & java -ea -cp "$MainJar;$TestJar" com.pecpool.api.example.PecpoolTestsKt
    if ($LASTEXITCODE -ne 0) { throw "Offline tests failed." }
}

switch ($Action) {
    "all" {
        Assert-Toolchain
        Remove-BuildOutput
        Compile-Main
        Compile-Tests
        Invoke-Tests
    }
    { $_ -in "compile", "jar" } {
        Assert-Toolchain
        Remove-BuildOutput
        Compile-Main
    }
    "test" {
        Assert-Toolchain
        Remove-BuildOutput
        Compile-Main
        Compile-Tests
        Invoke-Tests
    }
    "clean" {
        Remove-BuildOutput
    }
}
