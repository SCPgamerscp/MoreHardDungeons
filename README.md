# More Hard Dungeons

Minecraft Java Edition 1.20.1 向けの高難度ダンジョンModです。全10ダンジョン、3体のボス、4モードのポーションの魔法杖を収録しています。

## 1.6.1 の導入

Java 17 と Forge 47.2.0 を使用します。ワールドをバックアップし、旧版を外して次の2ファイルをサーバーと各クライアントの `mods` フォルダに入れてください。GeckoLib が導入済みの場合は重複を避けてください。

- [MoreHardDungeons-1.20.1-1.6.1.jar](MoreHardDungeons-1.20.1-1.6.1.jar)
- [geckolib-forge-1.20.1-4.7.4.jar](dependencies/geckolib-forge-1.20.1-4.7.4.jar)

1.6.1では、マリアのスポーンエッグの初期名がボス名に引き継がれる問題に対処しました。ゲーム内での確認は未実施です。[動作確認の記録](TESTS.md)に検証範囲を記載しています。

[日本語ガイド](README_JA.md) · [ソースコード](MoreHardDungeons/src/main) · [チェックサム](SHA256SUMS.txt)

## 開発

IntelliJ IDEA では [MoreHardDungeons](MoreHardDungeons/) をGradleプロジェクトとして開きます。リポジトリ直下からビルドする場合は次のコマンドを実行します。

```sh
cd MoreHardDungeons
./gradlew build
```

統合テストを含めて実行するには、同じディレクトリで `./gradlew -I ../integration.gradle runGameTestServer` を実行します。Windowsでは `./gradlew` を `gradlew.bat` に読み替えてください。

![慈愛の十字教会大聖堂](screenshots/Cathedral.png)
