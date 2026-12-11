# 試用版の確認手順（本番のPCで行う）

試用版（`projectxenon-0.1.0-pre.2.jar` など）を本番のPCで試し、開発機では確かめられないことを確かめるための手順。開発機はGPUを使えないので、FPSと、実際に走る列車の見た目はここで見る。

所要時間はおよそ1時間。全部を一度にやらなくてもよい。気づいたことは「記録するもの」の形でメモしておく。

## 1. 準備

1. **本番とは別の試用フォルダを作る。** WhyFiのフォルダを丸ごとコピーして、たとえば `XenonTrial` という名前にする。WhyFiそのものは書き換えない
2. 試用フォルダの `mods` で、次の3つを入れ替える
   - KaizPatchX：`src1.7.10_20200822+KaizPatchX-1.9.6.jar` を消し、[1.10.4](https://github.com/Kai-Z-JP/KaizPatchX/releases/tag/v1.10.4) を入れる（サーバーと同じ版）
   - UniMixins：`+unimixins-all-1.7.10-0.1.17.jar` を消し、[0.3.1以降](https://modrinth.com/mod/unimixins)の `+unimixins-all-1.7.10-*.jar` を入れる
   - Project Xenon：試用版のjarを入れる
3. ランチャーで試用フォルダを指すプロファイルを作る。メモリ（`-Xmx`）などのJVM引数は本番と同じにする
4. 一度起動してタイトル画面まで進め、終了する。`config/projectxenon.cfg` ができる

## 2. 起動の確認

`logs/fml-client-latest.log` を開き、次を探す。

| 探す文字 | 見ること |
| --- | --- |
| `Project Xenon` と `loaded. Features:` | 本MODが読み込まれ、機能の一覧が出ている |
| `[probe] Mixin applied` | 差し替えが当たっている |
| `[shaders]` | OptiFineのシェーダーが見つかった、という行が1行ある。`could not read` の警告が出ていないこと |
| `RTM model pack loading finished`（`profile` をオンにしたときだけ） | パックの読み込みの時間 |
| `[load_guard]`・`[render_guard]`・`[tick_guard]` | 出ていなければよい。出ていたら、その行の前後10行を控える |

あわせて、起動にかかった時間（ランチャーのボタンからタイトル画面まで）を、本番のフォルダと試用フォルダで1回ずつ測る。

## 3. 見た目の確認（サーバーに入って行う）

試用フォルダでいつものサーバーに入り、ふだん通り遊びながら次を見る。気になったら、同じ場所を本番のフォルダでも見て比べる。

- **車両**：扉・パンタグラフ・灯火・行き先表示などが本番と同じに動く
- **台車**：カーブと坂で、台車が車体からずれたり、急に消えたりしない
- **画面の端**：列車を画面の端に置くようにゆっくり視点を回したとき、まだ映っているはずの車両や台車が先に消えない。夜にヘッドライトの光が画面の端で途切れない
- **遠くの車両**：48ブロックより遠くを走る車両の扉やパンタグラフの動きが少しカクつくのは仕様（`script_replay`）。車両そのものの位置はなめらかに動く
- **初めて見る車両**：数フレーム遅れて現れるのは仕様（`async_texture`）。テクスチャが白いまま・黒いままにならない
- **半透明の部分**：窓ガラス・ヘッドライトの光・方向幕の周りなどが、本番と同じに透けて見える
- **信号機・設置物**：Signal Controller・ATSAssistの信号機や、駅の設置物が本番と同じに表示され、動く

おかしな表示を見つけたら、F2でスクリーンショットを撮り、場所と車両の形式を控える。そのうえで `config/projectxenon.cfg` の該当しそうな機能を `false` にして再起動し、直るか確かめる。

| 症状 | 切ってみる機能 |
| --- | --- |
| 映っているはずの車両・台車が消える | `vehicle_culling` |
| 遠くの車両の動きがおかしい | `script_replay` |
| 半透明の部分が欠ける・濃くなる | `translucent_skip` |
| テクスチャがおかしい | `fast_texture`、`async_texture` |
| 起動のあとモデルが崩れている | `fast_parse`、`fast_normals`、`skip_init_copy`、`parallel_load` |

## 4. シェーダー

OptiFineのシェーダーパックを入れた状態でも同じ場所を見る。シェーダーを使っている間は、描画を変える機能（`vehicle_culling`・`script_replay`・`translucent_skip`・`fast_texture`・`async_texture`）は自動で止まり、本番と同じ描き方になる。シェーダーのオン・オフを切り替えても、表示が崩れないことを確かめる。

## 5. FPSの比較

細かい測り方は [measure-fps.md](measure-fps.md) にある。手早く比べるなら、次のようにする。

1. `config/projectxenon.cfg` の `B:profile=false` を `true` にする
2. 列車がよく見える場所（駅など）で立ち止まり、60秒待つ
3. ログの `[profile] frames: fps=…` の行（10秒ごとに出る）を控える
4. 描画の機能（`vehicle_culling`・`script_replay`・`translucent_skip`）を3つとも `false` にして再起動し、同じ場所で同じことをする
5. シェーダーなしとありで、1回ずつ行う

比べ終わったら、機能を `true` に戻し、`profile` を `false` に戻す。

### チャンクの作り直し（立ち止まっていてもFPSが落ちるとき）

`profile` を `true` にしているあいだは、10秒ごとに次の行も出る。

```
[profile] chunk updates: rebuilt=… sections (…/s, … ms per frame, max … ms), requests: block=…, light=…, range=…
[profile]   chunk rebuild cause: block RTM:… <- TileEntity… x…
[profile]   chunk update source: block RTM:… <- TileEntity… x…
[profile]   chunk update spot: x y z RTM:… x…
```

- `rebuilt`：描画用のデータを作り直した区画（16×16×16）の数と、1フレームあたりの時間
- `chunk rebuild cause`：実際に作り直しになった区画を、その原因になった頼み（描き終わった区画を、もう一度作り直しの要る状態にした頼み）ごとに数えたもの。多い順に5つ。`(no request: new or moved section)` は、近づいたり動いたりして新しく描く区画
- `chunk update source`：作り直しを頼んだブロックの種類と、頼んだコード（RTMの装置のクラス、`NetHandlerPlayClient` ならサーバーから届いた変更）。多い順に5つ
- `chunk update spot`：作り直しを頼まれた回数の多い場所。多い順に5つ

誰も動いていない場所で立ち止まり、FPSが落ちたときの10秒分の行を控える。F3の1行目の「… chunk updates」も一緒に見る。

## 5b. 列車からの振り落とし

`ride_watch`（既定でオン）が、RTMの座席・床・車両に乗っている間の乱れをログに出す。振り落とされたら、そのまま遊び続けてよい。チャットに「列車に乗っている状態の乱れをログに記録しました」と出ていれば、記録できている。

ログ（`logs/fml-client-latest.log`）で `[ride_watch]` を探し、その行と直後の `recent packets` の行を控える。あわせて、そのときの様子（座っていたか・立ち乗りか・車内を歩いていたか、速さ、カーブや駅の近くか、スニークで戻ったか）をメモする。

| 出る文 | 意味 |
| --- | --- |
| `the seat/floor the player rides has no train on the client` | 乗っている座席・床から、クライアントで列車が見つからない |
| `the seat/floor is … m away from its place on the train` | 座席・床が、列車の上の本来の場所からずれている |
| `the player is … m away from what it rides` | プレイヤーが、乗っている物から離れている |
| `the moving train has not been updated on the client` | 走っている列車が、クライアントで動いていない（`NOT LOADED` が付いていれば、列車のいるチャンクが届いていない） |
| `no position packet for the moving train` | 走っている列車の位置が、サーバーから届いていない |
| `the player stopped riding without sneaking` | スニークしていないのに、乗っている状態が外れた |

## 6. サーバーの負荷（任意。シングルプレイかテストサーバーで）

OPの権限があるワールドで `/xenon profile 60` を打つ。60秒後に、RTMの物の更新が1tickのうちに使った時間と、いちばん重かった場所の座標がチャットに出る。列車を何本か走らせた状態で、その結果を控える。本番のサーバーで使うのは、管理者に入れてもらってから。

## 記録するもの

- 本番のフォルダと試用フォルダの起動時間
- `[profile]` の行（機能あり・なし、シェーダーあり・なし）
- おかしな表示のスクリーンショットと、場所・車両の形式・切って直った機能
- `[load_guard]`・`[render_guard]`・`[tick_guard]`・`[shaders]` の行

ログには利用者名などが含まれるので、共有するときや仕様書に貼るときは、上の行だけを抜き出す。

## 元に戻す

試用フォルダを消すだけでよい。本番のフォルダとワールドのデータには手を入れていない。本MODはワールドのデータの形式を変えないので、試用フォルダで入ったサーバーやワールドも、本番のフォルダでそのまま開ける。
