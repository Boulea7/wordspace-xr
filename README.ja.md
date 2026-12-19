# WordSpace 空間単語カード
[简体中文](README.md) · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

**PICO Space Pro** でオフラインで使える英単語帳です。発音を聞いて中国語の意味を思い出したら、自分のペースでカードを裏返します。短い間隔での練習と SM-2 を組み合わせ、自己評価に応じて次の復習日を決めます。

![単語カードと評価ボタン](store/poster-2560x1440.jpg)

## 最初のカードを試す

1. 「空间单词卡」を開き、CET-4（1,000 枚）、CET-6（800 枚）、日常英単語（300 枚）からデッキを選びます。初期設定は新出単語が 1 日 20 語です。表示言語は簡体字中国語と英語です。
2. 端末のオフライン音声で発音を聞き、**Show answer** または `Space`、`Enter` で答えを表示します。次回までの間隔を見て、`1` Again、`2` Hard、`3` Good、`4` Easy のいずれかを選びます。`R` で再生し直し、`Esc` で戻れます。直前の評価は取り消せます。
3. 統計用の別ウィンドウを開いてもう 1 枚評価し、両方の画面で件数と 18 週間の学習カレンダーを確認します。Again が通算 2 回になると苦手な単語の一覧に加わり、3 回連続で Again 以外を選ぶと一覧から外れます。

## 例文付きのカードを取り込む

内蔵の 2,100 枚には例文がありません。次の内容を UTF-8 の CSV として保存し、初期設定で読み込みます。先頭 10 行のプレビューで有効なカードが 1 枚あることを確かめ、デッキを作成して裏面の例文を確認します。

```csv
word,meaning,example
harbor,港口,The ship entered the harbor.
```

TSV、セミコロン区切り、縦棒区切り、Anki Notes のプレーンテキストにも対応します。APKG とメディアは対象外です。上限は 1 ファイル 5 MB、20,000 行です。文字化けや列のずれがあれば、文字コード（UTF-8 または GBK）と区切り文字を指定してください。ファイル内の重複は最初の 1 件だけを残します。既存デッキとの重複は件数のみ表示し、毎回新しいデッキを作成します。

ログインや通信は不要です。進捗はアプリ専用領域に保存されます。**Settings → Data & privacy** から保存先を選び、学習データを CSV、進捗を JSON で書き出せます。[プライバシーポリシー](PRIVACY.md)

## ビルドと動作確認

対象は PICO OS 6 / Android 16、PICO Spatial SDK 6.3.4、`arm64-v8a` です。JDK 21（Vibe Lab では 17）、Android SDK 35、Platform Tools を用意し、2 行目の実行前に接続を許可したヘッドセットをつなぎます。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

パッケージ名は `io.github.boulea7.wordspace` です。リリース用 APK は未署名です。ポスターと[画像集](store/README.md)には JVM 上で描画した Compose 画面を使っています。視線とピンチ操作、コントローラー、キーボード、オフライン音声、[30 分間の連続動作](docs/SOAK_CHECKLIST.md)は実機での確認が残っています。

[開発参加と CI](CONTRIBUTING.md) · [設計と検証記録](docs/WORDSPACE.md) · [仕様](docs/SPEC.md) · [3 分間のデモ](docs/ROADSHOW.md) · [問題の報告](https://github.com/Boulea7/wordspace-xr/issues)

## コード、単語データ、ストア画像のフォント

[Apache-2.0](LICENSE) · [ECDICT](https://github.com/skywind3000/ECDICT) (skywind3000 / Linwei, [MIT](third_party/ECDICT/LICENSE)) · [Noto Sans SC (OFL 1.1)](tools/fonts/NotoSansSC-OFL.txt)

[単語データの出典](third_party/README.md) · [アプリ内のライセンス表記](app/src/main/assets/legal/README.md)
