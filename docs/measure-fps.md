# 描画の計測手順（本番のPCで行う）

段階2の「導入前の計測」のうち、描画の重さ（FPS）を測る手順。開発機はリモートデスクトップでGPUを使えないため、描画は本番のPC（Windows 10、RTX 3060 Ti）で測る。

## 準備

1. **本番とは別の計測用フォルダを作る。** WhyFiのフォルダを丸ごとコピーして、たとえば `XenonBench` という名前にする。WhyFiそのものは書き換えない
2. 計測用フォルダの `mods` で、次の3つを入れ替える
   - KaizPatchX：`src1.7.10_20200822+KaizPatchX-1.9.6.jar` を消し、[1.10.4](https://github.com/Kai-Z-JP/KaizPatchX/releases/tag/v1.10.4) を入れる
   - UniMixins：`+unimixins-all-1.7.10-0.1.17.jar` を消し、[0.3.1以降](https://modrinth.com/mod/unimixins)の `+unimixins-all-1.7.10-*.jar` を入れる
   - Project Xenon：`build/libs/` の配布用jar（`-dev`・`-sources`の付かないもの）を入れる
3. 計測用フォルダの `config/projectxenon.cfg` を次のようにする（なければ一度起動すると作られる）

   ```
   features {
       B:fast_normals=false
       B:probe=true
       B:profile=true
       B:script_cache=false
   }
   ```

   `script_cache`と`fast_normals`は読み込みを速くする機能（段階3）。まずはこの2つを`false`にして「導入前」として測る

4. ランチャーで計測用フォルダを指すプロファイルを作る。メモリ（`-Xmx8G`）などのJVM引数は本番と同じにする

## 場面

同じ場面を毎回再現できるように、シングルプレイのワールドを1つ作って保存しておく。

- スーパーフラット、クリエイティブ、時刻は昼で固定（`/gamerule doDaylightCycle false`、`/time set 6000`）、天気は晴れで固定
- 直線のレールを5本並べ、各レールに10両編成を1本ずつ置く（合計50両）。車両の形式は本番でよく走るもの（たとえばHC23000）にそろえる
- 編成は止めたままにする（動かすと場面が毎回変わるため）
- 計測する位置と向きを決め、座標を書き留める。たとえば編成の端から全体が見える位置

## 設定

毎回同じにする。

| 項目 | 値 |
| --- | --- |
| ウィンドウ | 1920×1080のウィンドウ表示（全画面にしない） |
| 描画距離 | 本番でいつも使う値 |
| VSync | オフ |
| 最大フレームレート | 無制限 |
| OptiFineのシェーダー | オフで1回、いつものシェーダーパックで1回 |

## 測り方

1. ゲームを起動し、計測用ワールドに入る
2. `/tp <x> <y> <z> <向き> <見下ろす角度>` で決めた位置に立つ
3. 何も操作せずに60秒待つ（最初の10秒は読み込みの影響が出るので捨てる）
4. ゲームを終了する
5. `logs/fml-client-latest.log` から `[profile]` の行を取り出す。10秒ごとに次の2行が出る

   ```
   [profile] frames: fps=…, avg=… ms, p99=… ms, max=… ms (… frames / 10.0 s)
   [profile] rtm per frame: vehicles=… (… ms: normal pass … ms, translucent pass … ms), script render calls=… (pick passes …), rails=… (… ms)
   ```

6. これを3回くり返し、2回目以降の `fps` と `avg`、`vehicles` の時間の中央値を使う

起動の直後に出る `[profile] RTM model pack loading finished` の行（パック読み込みの時間）も、本番のPCでの値として控えておく。

### 読み込みを速くする機能の確認

上の計測が終わったら、`config/projectxenon.cfg` の `script_cache` と `fast_normals` を `true` にして、もう一度同じ手順で測る。

- `[profile] RTM model pack loading finished` の `wall=` が短くなっているか
- 同じ位置のスクリーンショット（F2）で、車両・レール・信号機などの見た目が `false` のときと同じか（扉・パンタグラフ・灯火の状態も含めて）
- HC400だけは、本MODと関係なく起動のたびに旧版と新版の見た目が入れ替わることがある（同じパスのファイルを持つパックが2つあるため。docs/spec.md「段階3の記録」）。比べるときは除く

## 記録するもの

- 各回の `[profile]` の行
- シェーダーのオン・オフ
- 計測した位置の座標と向き、車両の形式
- 同じ位置のスクリーンショット（F2）。導入後と見た目を比べるために使う

ログには利用者名などが含まれるので、仕様書に貼るときは `[profile]` の行だけにする。

## 半透明の段の時間（2026-12-10に追加）

`vehicles=` の行に、車両の描画時間を通常の段（`normal pass`）と半透明の段（`translucent pass`）に分けて出すようにした。B4（半透明の段で不透明な面を省く）を入れる前と後で、この2つを比べる。ここに出るのはCPUの時間で、GPUの時間（画素を塗る時間）は入らない。GPUのほうが重いときは、`fps`の変化で見る。

## 描画命令の数とGPUの時間（2026-12-13に追加、B2を決めるため）

10秒ごとに、次の行も出るようにした。

```
[profile] rtm draws per frame: model types=…, part draws=… (list calls …, … ms cpu), replays=… (part draws inside …), vehicle gpu=… ms (… measured, … skipped)
```

| 項目 | 意味 |
| --- | --- |
| `model types` | 1フレームに描いた形式（描画スクリプトの種類）の数。台車の形式も入る |
| `part draws` | 部品を描いた回数（`Parts.render`）。形式ごとにまとめて描けたときに、どこまで減らせるかの目安になる |
| `list calls`・`ms cpu` | 部品の表示リストを呼んだ回数と、その呼び出しにかかったCPUの時間（ドライバーの手間） |
| `replays`・`part draws inside` | `script_replay`の記録を再生した回数と、その記録に入っている部品の描画の数。再生した分は`part draws`に入らないので、足したものが実際の部品の描画の数 |
| `vehicle gpu` | 車両の描画にGPUがかけた時間（1フレームあたり）。GPUが対応していなければ`unsupported` |

B2（同じ形式の車両をまとめて描く）が効くのは、`ms cpu`か`vehicle gpu`が1フレームの時間（`avg`）の大きな割合を占めるときだけ。どちらも小さければ、B2を作っても速くならない。シェーダーを切った状態と、いつものシェーダーパックの状態の両方で測ってほしい。
