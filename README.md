# Project Xenon

Minecraft 1.7.10のRTM（[KaizPatchX](https://github.com/Kai-Z-JP/KaizPatchX)）に追加で入れる、非公式の改善パッチMODです。起動の遅さ・描画の重さ・不具合とクラッシュ・サーバー負荷の改善を目指しています。

> 開発中です（段階3：読み込みの高速化）。入っている機能はまだ一部です。

仕様と進み具合は [docs/spec.md](docs/spec.md) にまとめています。

## 前提MOD

| 区分 | 必要なもの |
| --- | --- |
| 本体 | Minecraft 1.7.10、Forge 10.13.4.1614、Java 8 |
| RTM | [KaizPatchX](https://github.com/Kai-Z-JP/KaizPatchX/releases) 1.10.4 |
| Mixinローダー | [UniMixins](https://modrinth.com/mod/unimixins) 0.3.1以降（`+unimixins-all-1.7.10-*.jar`） |

## 注意事項

- 本MODはKaizPatchXの追加MODです。KaizPatchX 1.10.4とUniMixins 0.3.1以降が必要です
- 本MODはRTMの車両・レール・信号機などの描画を軽くします。地形の描画は変更しません。地形も軽くしたい場合は、AngelicaやBeddiumとの併用をおすすめします
- Minecraft本体の描画処理の一部（TileEntityとエンティティの描画）にも手を入れています。他の描画系MODとの組み合わせで表示が崩れたときは、設定で該当する機能を切ってください
- Angelica・Beddium・OptiFine・FalseTweaks・CrossTieを検出した場合、重なる機能は自動で止まります（止まった機能はログで確認できます）
- 一部のパックでは、描画スクリプトの動きが変わることがあります。その場合は除外リストに追加してください
- 独自の描画（GPUスキニングなど）は、シェーダーパックを使っているときやGPUが対応していないときは自動で従来の描き方に戻ります。そのため環境によって効果が変わります
- ワールドのデータ形式は変えません。本MODを外しても同じワールドを開けます
- 不具合を報告するときは、まず本MODを外して再現するか確かめてください。本MOD由来の不具合をKaizPatchXや他のMODの作者に報告しないようお願いします
- 本MODは非公式です。KaizPatchXやRTMの作者とは関係ありません

## 設定

`config/projectxenon.cfg` で機能ごとにオンオフできます。切った機能は読み込まれず、元のRTMの挙動に戻ります。変更後はゲームを再起動してください。

| 項目 | 既定 | 内容 |
| --- | --- | --- |
| `script_cache` | オン | 描画・音声スクリプトを1回だけコンパイルして使い回す（A3）。CrossTieが入っているときは自動で止まる |
| `fast_normals` | オン | モデルの頂点法線の計算を速くする（A9）。計算の結果は変わらない |
| `skip_init_copy` | オン | 描画スクリプトがモデルに触れないとき、スクリプトの準備の前のモデルの複製を省く（A9b）。`settings` の `verify_skip_init_copy` を `true` にすると、省かずに判断が正しいかだけを確かめてログに出す |
| `parallel_load` | オン | パックを複数のスレッドで読み込む（A2）。スレッド数は `settings` の `load_threads`（0なら「コア数−1」）。RTMの「ModelPack load speed」が2（既定）のときだけ効く |
| `fix_model_init_race` | オン | 複数スレッドで読み込むと、台車など共有のモデルが表示されなくなることがある不具合を直す（C2）。`parallel_load` に必要 |
| `profile` | オフ | 計測用。読み込みの内訳と、ゲーム中のフレーム時間・RTMの描画時間をログに出す |
| `probe` | オン | 動作確認用。KaizPatchXの初期化でログを1行出すだけ |

## ビルド

1. JDK 25を用意する（Gradleの実行用。1.7.10向けのJava 8とJabel用のJDK 17は、Gradleが必要に応じて取得します）
2. KaizPatchX 1.10.4のjarを[GitHubのリリース](https://github.com/Kai-Z-JP/KaizPatchX/releases/tag/v1.10.4)から入手し、`libs/KaizPatchX-1.10.4.jar` という名前で置く。このjarはリポジトリに入れず、配布もしません
3. ビルドと開発用クライアントの起動

```bash
./gradlew build
```

```bash
./gradlew runClient
```

できたjarは `build/libs/` に出ます（`-dev`・`-sources`の付かないものが配布用）。

## ライセンス

[MIT](LICENSE)。© 2026 葛城ひなた（X: [@k_hinata_vrc](https://x.com/k_hinata_vrc)）

KaizPatchX（LGPLv3）やCrossTie（LGPLv3）などのコードは含んでいません。

---

## English

Project Xenon is an unofficial add-on patch mod for [KaizPatchX](https://github.com/Kai-Z-JP/KaizPatchX) (RTM) on Minecraft 1.7.10. It aims to improve loading time, rendering performance, stability and server load. **Work in progress — only some features are in so far.**

### Requirements

- Minecraft 1.7.10, Forge 10.13.4.1614, Java 8
- KaizPatchX 1.10.4
- UniMixins 0.3.1 or later

### Notes

- This mod is an add-on for KaizPatchX. It requires KaizPatchX 1.10.4 and UniMixins 0.3.1 or later.
- It makes rendering of RTM trains, rails, signals and similar objects lighter. Terrain rendering is not changed; for that, Angelica or Beddium are recommended.
- It also touches part of Minecraft's own rendering (TileEntity and entity rendering). If anything looks broken together with another rendering mod, turn off the related feature in the config.
- If Angelica, Beddium, OptiFine, FalseTweaks or CrossTie is detected, overlapping features are turned off automatically (see the log for which ones).
- With some packs, render scripts may behave differently. In that case, add the pack to the exclusion list.
- Custom rendering (such as GPU skinning) falls back to the original rendering when a shader pack is in use or the GPU lacks support, so results vary by environment.
- The world data format is not changed. You can remove this mod and still open the same world.
- Before reporting a bug, check whether it still happens without this mod. Please do not report issues caused by this mod to the authors of KaizPatchX or other mods.
- This mod is unofficial and not affiliated with the authors of KaizPatchX or RTM.

### License

MIT. © 2026 Katsuragi Hinata (X: [@k_hinata_vrc](https://x.com/k_hinata_vrc))
