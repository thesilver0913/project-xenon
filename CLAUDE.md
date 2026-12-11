# Project Xenon — 引き継ぎメモ

Minecraft 1.7.10のRTM（KaizPatchX）の不都合（起動の遅さ・描画の重さ・不具合とクラッシュ・サーバー負荷）を直す追加パッチMOD。

**仕様の正本は `docs/spec.md`。** 作業の前に必ず読み、決定や実装の記録はそこに追記する。Claudeのドキュメント「RTM 1.7.10 改善パッチMOD 仕様書」は2026-12-09時点の写しなので、更新しなくてよい。

## 方針（決定済み）

- 名前：Project Xenon。リポジトリ：`C:\Users\miren\Documents\GitHub\rtm-xenon`
- ライセンス：MIT
- 形：KaizPatchXに追加で入れるMOD。KaizPatchXのjarは書き換えず、配布もしない
- 差し替えはUniMixins経由のMixinだけで行う。ASMの直接書き換えは使わない。`@Overwrite`は使わず、`@Inject`・`@Redirect`・MixinExtrasの`@WrapOperation`で済ませる
- 機能ごとにMixin設定ファイルを分け、設定で切った機能はその設定ごと読み込まない
- セーブデータの形式は変えない。本MODを外しても同じワールドが開けること
- KaizPatchX（LGPLv3）、CrossTie（LGPLv3）、fixRTM、Angelicaなどは**読んで挙動を確かめるだけ**。コードは写さない
- 画面サンプル・テストデータ・ログの例などに本名を出さない。人名が要るときは「ひなた」を使う
- 公開物のクレジット（著作権者）は活動名「葛城ひなた」。問い合わせ先は渡瀬裕貴（X: @yuuki_watase）
- 返答・コメント・ドキュメントは日本語

## 対象環境

| 区分 | 内容 |
| --- | --- |
| 本体 | Minecraft 1.7.10、Forge 10.13.4.1614、Java 8 |
| RTM | KaizPatchX 1.10.4（本番サーバー hakata.nissy.work と同じ版） |
| Mixinローダー | UniMixins 0.3.1以降（CrossTieと同じ前提） |
| 併用を確かめるMOD | Signal Controller、ATSAssist、WebCTC、IFTTT、OptiFine（本番で使用中） |
| 併用しないMOD | CrossTie（2026-12-10に決定。どちらか片方だけを入れる前提。共存のための作業はしない） |

## フォルダの扱い

- `D:\users\miren\Minecraft Game Directory\WhyFi`：**本番のクライアント。読むだけで、書き換えない。** MODやパックの一覧、ログの確認に使う
- テスト用のMinecraftは本番とは別のフォルダに作る
- RTMのパック（zip）は改造の許可をもらったものだけを使い、リポジトリには入れない（`.gitignore`で除外）
- KaizPatchXのjarもリポジトリには入れない（`libs/`に置いて`.gitignore`で除外し、READMEに入手先を書く）

## git

- ユーザー名とメールは thesilver0913 のものを使う
- mainブランチに直接コミットする。リモートは GitHub の `thesilver0913/project-xenon`（パブリック）。pushはユーザーに頼まれたときだけ行う
- コミットメッセージの末尾に `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>` を付ける

## 段階0：開発環境（最初にやること）

1. `git init`、`.gitignore`（`build/`、`run/`、`libs/*.jar`、`.gradle/`、IDEの設定、RTMパック）
2. 1.7.10向けのビルド環境を用意する。候補はGTNHのExampleModテンプレート（RetroFuturaGradle）。UniMixinsやMixinExtrasの扱いが整っているので、まずこれを確かめる。だめなら従来のForgeGradle 1.2
3. KaizPatchX 1.10.4を`compileOnly`の依存に入れ、開発用クライアントでも読み込まれるようにする
4. UniMixinsを依存に入れ、空のMixin（たとえばKaizPatchXの初期化にログを1行出すだけ）を1つ書く
5. `config/projectxenon.cfg`の読み込みの骨組みを作る（機能ごとのオンオフ。中身は空でよい）
6. LICENSE（MIT、著作権者は「葛城ひなた」）とREADME（概要、前提MOD、注意事項は`docs/spec.md`の「公開時の説明文に入れる注意事項」から）

### 段階0の完了条件

- 開発用クライアントがKaizPatchX 1.10.4・UniMixinsと一緒に起動し、空のMixinのログが出る
- 本MODを外しても、同じ開発用ワールドが開ける
- 結果を`docs/spec.md`の段階0に記録し、チェックを入れる

## 次の段階

段階1は「KaizPatchXの読み込みと描画の処理を読み、差し替え点の一覧を作る（CrossTieの差し替え点も並べる）」。詳細は`docs/spec.md`の「進め方と決めてほしいこと」。

## 参考

- JTO（JapanTrainOperation、`C:\Users\miren\Documents\GitHub\japan-train-operation`）のJTO DevKitで、読み込みと描画の計測をしている。Project Xenonの効果の見積もりにはその数値と手法を使う（詳細は`docs/spec.md`の機能A・B）
- 本番の調査結果（2026-12-09）は`docs/spec.md`の「本番環境の調査結果」にある
