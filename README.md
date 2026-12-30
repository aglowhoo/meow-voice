# Meow Voice

声で残すメモと、声で指定するタイマーのアプリです（Android 13 以上）。

## 画面

<p>
  <img src="screenshots/list.png" alt="メモの一覧" width="200">
  <img src="screenshots/record.png" alt="録音中の画面" width="200">
  <img src="screenshots/timer.png" alt="タイマーの画面" width="200">
  <img src="screenshots/dark.png" alt="ダークの画面" width="200">
</p>

## できること

- 「話す」を押して録音し、文字にして残す
- 「3分タイマー」のように話すと、タイマーがすぐ始まる（取り消せます）
- 手で追加するタイマー。複数を同時に動かせて、＋1分で延ばせます
- メモの再生、文字の直し、検索、削除、共有
- ホーム画面のウィジェットと、通知欄の常駐通知から話せる
- 録音と文字を ZIP ファイルに書き出す
- ライト / ダーク

インターネット周りの権限は要求しません。録音と文字は端末の中だけに保存されます。

文字起こしには、端末の中で動く音声認識を使います。日本語の認識が使えない端末では、録音と、手で追加するタイマーだけが使えます。

## 入れ方

[Releases](../../releases) から最新の APK を入れます。

[Obtainium](https://github.com/ImranR98/Obtainium) を使うと、更新も Obtainium から受け取れます。Obtainium でアプリを追加し、ソースの URL にこのリポジトリの URL を入れてください。

APK の署名の証明書（SHA-256）は次のとおりです。

```
08:fb:ad:9e:6b:de:fc:66:ee:06:88:44:26:3b:2d:b3:ac:3c:e1:dd:7c:1b:74:fe:75:40:2a:a3:e4:80:45:7b
```

## ライセンス

© 2026 aglowhoo. All rights reserved.
ソースコードは閲覧用に公開しています。無断での複製・改変・再配布はご遠慮ください。

アプリに同梱しているフォント（Gen Interface JP、SIL Open Font License 1.1）とライブラリ（Apache License 2.0）のライセンスは、アプリの「設定 → ライセンス」で読めます。
