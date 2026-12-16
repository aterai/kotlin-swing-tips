> **English summary:** Instructions for AI coding agents working in this repository.
> This project ports the Java Swing examples from [java-swing-tips](https://github.com/aterai/java-swing-tips) to Kotlin (`examples/<Name>/src/main/kotlin/example/App.kt`).
> Reply in the user's language (Japanese by default). Write code comments in English.
> Build each example with Gradle in plain console mode, check success by exit code, and read only the tail of a failed build log.
> Pass commit messages with `git commit -F <file>` and do not start any line with `@`.
> A Claude Code hook (`.claude/hooks/kotlin-check.sh`) compiles and ktlint-formats an example after each edit when `jq`, `gradle` and `ktlint` are on `PATH`.

# Project Overview
- [java-swing-tips](https://github.com/aterai/java-swing-tips) のサンプルコードを Kotlin に移植するプロジェクト
- 各サンプルは `examples/<Name>/src/main/kotlin/example/App.kt` にあり、`examples/<Name>/build.gradle` で個別にビルドする

# 言語
- 回答はユーザーの言語に合わせること(既定は日本語)
- ソースコード中のコメントは基本は英語、指示がある場合は日本語、英語を併記すること

## Gradleビルド
- ビルドは `gradle <task> --console=plain` で実行する
- 成功の確認は `-q` を付け、終了コードで判断する
- 失敗したら `-q` を外し、ログを `build/gradle.log` に保存して末尾60行を読む
- ログ全文を貼り直さない。必要な箇所は `grep` で探す

## Git
- コミットメッセージは `git commit -F <file>` で渡す(`-m` とヒアドキュメントの組み合わせは使わない)
- コミットメッセージに Javadoc タグ等の `@` 始まりの行を含めない

## Claude Code
- `.claude/hooks/kotlin-check.sh`: `examples/` 配下の `*.kt` を編集すると、そのサンプルを `gradle clean compileKotlin` でコンパイルし、`ktlint --format` で整形する(`jq`、`gradle`、`ktlint` が `PATH` に無い環境では何もしない)
- 個人用の設定は `.claude/settings.local.json`、個人用の指示は `~/.claude/CLAUDE.md` に置く(リポジトリに `CLAUDE.md` や `CLAUDE.local.md` を置くと `AGENTS.md` が読まれなくなる)
