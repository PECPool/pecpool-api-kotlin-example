#!/usr/bin/env sh
set -eu

action=${1:-all}
if [ "$#" -gt 1 ]; then
  printf '%s\n' 'Usage: sh build.sh [all|compile|test|jar|clean]' >&2
  exit 2
fi

check_toolchain() {
  if ! command -v kotlinc >/dev/null 2>&1; then
    printf '%s\n' 'Kotlin compiler 2.4.10 is required (kotlinc was not found).' >&2
    exit 2
  fi
  compiler_version=$(kotlinc -version 2>&1)
  case "$compiler_version" in
    *'kotlinc-jvm 2.4.10 '*) ;;
    *)
      printf '%s\n' 'Kotlin compiler 2.4.10 is required.' >&2
      exit 2
      ;;
  esac
  if ! command -v java >/dev/null 2>&1; then
    printf '%s\n' 'JDK 17 is required (java was not found).' >&2
    exit 2
  fi
  java_version=$(java -version 2>&1)
  java_major=$(printf '%s\n' "$java_version" | sed -n 's/.*version "\([0-9][0-9]*\)\..*/\1/p' | sed -n '1p')
  if [ -z "$java_major" ] || [ "$java_major" -lt 17 ]; then
    printf '%s\n' 'JDK 17 or newer is required.' >&2
    exit 2
  fi
}

clean_build() {
  rm -rf -- build
}

compile_main() {
  mkdir -p build
  kotlinc @main-sources.txt \
    -Werror -progressive -language-version 2.4 -api-version 2.4 \
    -Xjdk-release=17 -include-runtime \
    -d build/pecpool-api-kotlin-example.jar
}

compile_tests() {
  kotlinc @test-sources.txt \
    -Werror -progressive -language-version 2.4 -api-version 2.4 \
    -Xjdk-release=17 \
    -classpath build/pecpool-api-kotlin-example.jar \
    -Xfriend-paths=build/pecpool-api-kotlin-example.jar \
    -d build/pecpool-api-kotlin-example-tests.jar
}

run_tests() {
  java -ea -cp 'build/pecpool-api-kotlin-example.jar:build/pecpool-api-kotlin-example-tests.jar' \
    com.pecpool.api.example.PecpoolTestsKt
}

case "$action" in
  all)
    check_toolchain
    clean_build
    compile_main
    compile_tests
    run_tests
    ;;
  compile|jar)
    check_toolchain
    clean_build
    compile_main
    ;;
  test)
    check_toolchain
    clean_build
    compile_main
    compile_tests
    run_tests
    ;;
  clean)
    clean_build
    ;;
  *)
    printf '%s\n' 'Usage: sh build.sh [all|compile|test|jar|clean]' >&2
    exit 2
    ;;
esac
