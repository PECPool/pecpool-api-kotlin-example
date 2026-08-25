# GitHub Publication Guide

Use these values when creating the repository.

## Repository Settings

| Field | Value |
| --- | --- |
| Owner | `PECPool` |
| Repository name | `pecpool-api-kotlin-example` |
| Visibility | Public |
| Description | `Official PECPool Kotlin API example with HMAC-SHA256 signing, typed models, secure configuration, and offline tests.` |
| Website | `https://api.pecpool.com/` |
| License | MIT, already included |

Do not ask GitHub to create another README, `.gitignore`, or license when creating the empty repository; those files already exist in this package.

## Suggested Topics

```text
pecpool
kotlin
kotlin-jvm
kotlin2
jvm
jdk17
java-http-client
bitcoin
bitcoin-mining
mining-pool
api-client
rest-api
hmac-sha256
openapi
security
example-project
```

## Upload the ZIP Contents

1. Create the empty public repository with the exact settings above.
2. Extract `pecpool-api-kotlin-example.zip` on your computer.
3. Open the new repository and choose **Add file → Upload files**.
4. Select every extracted file, including files whose names begin with a dot.
5. Confirm that `README.md`, all `.kt` files, source lists, build scripts, and hidden configuration files are at the repository root.
6. Commit with a message such as `Add Kotlin API example`.

The ZIP has no enclosing project directory, so its contents are already arranged for a direct root upload. Kotlin package directories are created only inside ignored build output.

## Command-Line Alternative

After extracting the ZIP into an empty local directory:

```bash
git init
git add .
git commit -m "Add Kotlin API example"
git branch -M main
git remote add origin https://github.com/PECPool/pecpool-api-kotlin-example.git
git push -u origin main
```

Authenticate through your normal GitHub credential manager. Never paste a personal access token or PECPool API credential into a tracked file.

## Recommended Repository Features

- Enable issues for reproducible example-code problems.
- Enable protected vulnerability reporting.
- Enable secret scanning and push protection where available.
- Add branch protection for `main` if multiple maintainers contribute.
- Require warning-free compilation, offline tests, and a clean executable JAR build before merging.

An optional GitHub Actions workflow is not included because this deliverable intentionally keeps every uploadable file at the root and avoids prescribing organization-specific CI permissions.

## Pre-Publication Checklist

- [ ] Repository name and description exactly match this guide.
- [ ] Homepage is the official API address.
- [ ] All files are at the repository root.
- [ ] Hidden files were uploaded.
- [ ] `.env` is absent and `.env.example` contains placeholders only.
- [ ] `sh build.sh all` or `./build.ps1 all` succeeds.
- [ ] `java -jar build/pecpool-api-kotlin-example.jar --help` works without credentials.
- [ ] `java -jar build/pecpool-api-kotlin-example.jar self-test` passes without credentials.
- [ ] No `.class`, JAR, or generated `build/` content is committed.
- [ ] No real key, secret, account data, log, or response content is present.
- [ ] README links open the official PECPool domains.

Expected repository URL after publication:

```text
https://github.com/PECPool/pecpool-api-kotlin-example
```
