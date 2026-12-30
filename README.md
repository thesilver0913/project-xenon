# Project Xenon

Minecraft 1.7.10のRTM（[KaizPatchX](https://github.com/Kai-Z-JP/KaizPatchX)）に追加で入れる、非公式の改善パッチMODです。起動の遅さ・描画の重さ・不具合とクラッシュ・サーバー負荷の改善を目指しています。

> 開発中です（段階3：読み込みの高速化）。入っている機能はまだ一部です。

仕様と進み具合は [docs/spec.md](docs/spec.md) にまとめています。試用版を試す手順は [docs/trial.md](docs/trial.md) にあります。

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
- 伯方サーバーの管理者が作ったKaizPatchXの軽量化フォーク（[rtm-multithreaded](https://github.com/Nishi0622/rtm-multithreaded)）と一緒に入れると、フォークが本体の中で行っている機能（`script_cache`・`parallel_load`・`fast_te_list`・`signal_redraw`・`login_packet_guard`・`vehicle_render_distance`・`fix_script_init`・`fix_formation_chunk`・`fix_seat_dup`・`fix_formation_id`・`chunk_force_skip`・`rail_base_no_tick`・`te_no_tick`・`signal_notify`・`datamap_skip_same`・`protection_login_self`・`tracking_mask`・`train_nbt_watcher`・`fix_rail_section_order`・`pack_digest_cache`・`file_listing_cache`・`archive_index`・`sound_zip_index`・`script_missing_once`・`vehicle_part_tick`・`vehicle_packets`・`formation_send_align`・`bogie_search`）は、本MODの側で自動で止まります
- CrossTieとの併用は想定していません。CrossTieとは片方だけを入れてください。両方が入っていると、本MODは重なる機能を止め、ログに警告を出します
- Angelica 2.2.52・Hodgepodge 2.8.23・ArchaicFix 0.8.2との併用を試験用の環境で確かめました（車両の見た目が変わらないこと、本MODの機能がすべて働くこと）。Angelicaを入れる場合は、UniMixins 0.1.23以上とGTNHLib 0.11.19以上が要ります。AngelicaとOptiFineは一緒に使えません
- OptiFine・Angelica・SwanSongのシェーダーパックを使っている間は、描画を変える機能は自動で止まります（SwanSongでは、車両の間引きだけは働きます。影を描くときは、SwanSongの影の範囲の判定で省きます）
- 一部のパックでは、描画スクリプトの動きが変わることがあります。その場合は除外リストに追加してください
- 独自の描画（GPUスキニングなど）は、シェーダーパックを使っているときやGPUが対応していないときは自動で従来の描き方に戻ります。そのため環境によって効果が変わります
- ワールドのデータ形式は変えません。本MODを外しても同じワールドを開けます
- サーバー側の直し（「サーバーに入れる」と書いた機能）は、サーバーに本MODを入れると効きます。プレイヤーが本MODを入れていなくても、そのサーバーに入れます
- 不具合を報告するときは、まず本MODを外して再現するか確かめてください。本MOD由来の不具合をKaizPatchXや他のMODの作者に報告しないようお願いします
- 本MODは非公式です。KaizPatchXやRTMの作者とは関係ありません

### メモリの割り当て（-Xmx）について

- `-Xmx` は、PCのメモリ（物理メモリ）から最低4GBほど残る値にしてください。Javaのヒープの外でも、グラフィックドライバーやテクスチャ、OpenGLの描画リストがメモリを使います。ヒープを大きくしすぎると、ヒープは空いているのにPC側のメモリが足りなくなり、ドライバーの中で落ちることがあります（ログにJavaの例外が出ず、`hs_err_pid*.log` だけが残る落ち方です）
- 目安：メモリ16GBのPCなら `-Xmx6G`〜`-Xmx8G`。パック60本ほどの環境では、読み込み直後に使うヒープは0.5GBほどです
- `memory_guard` の警告が何度も出るときは、`-Xmx` を少し増やすか、使わないパックを外してください

## 設定

`config/projectxenon.cfg` で機能ごとにオンオフできます。切った機能は読み込まれず、元のRTMの挙動に戻ります。変更後はゲームを再起動してください。

| 項目 | 既定 | 内容 |
| --- | --- | --- |
| `script_cache` | オン | 描画・音声スクリプトを1回だけコンパイルして使い回す（A3）。CrossTieが入っているときは止まる |
| `fast_normals` | オン | モデルの頂点法線の計算を速くする（A9）。計算の結果は変わらない |
| `fast_parse` | オン | モデルファイル（MQO・OBJ）の解析を速くする（D1）。fixRTMのキャッシュがないとき（初回やパックの更新後）だけ効く。結果は変わらない |
| `translucent_skip` | オン | 車両の半透明の段で、半透明の画素に触れる面だけを描く（B4）。不透明な画素にしか触れない面はこの段で何も描かないので、見た目は変わらない。`settings` の `translucent_skip_clear`（既定 true）で、完全に透明な画素も「描かなくてよい画素」として扱い、部品のすき間を透明にしているパック（HC13000など）でも効くようにする（そのすき間が後ろの半透明の物を隠さなくなる。false で元と1画素も変わらない判定に戻る）。シェーダーを使っている間と、透明度やテクスチャの状態を変えるスクリプトのモデルでは働かない。SwanSongのシェーダーでだけは、`settings` の `translucent_skip_shaders` を true にすると働く（既定 false。半透明の段の描画時間がおよそ半分になるが、車両によっては屋根の縁などにうっすら白い点が出る。シェーダーの下では、完全に透明な画素も数える判定になる）。CrossTieが入っていれば自動で止める |
| `light_skip` | オン | 車両の発光の段（灯火や窓の明かり。灯火の状態ごとに最大3回、車体を描き直す）で、発光用のテクスチャの見える画素に触れる面だけを描く（B3）。完全に透明な画素にしか触れない面はこの段で何も描かないので、見た目は変わらない。シェーダーを使っている間と、透明度やテクスチャの状態を変えるスクリプトのモデルでは働かない。CrossTieが入っていれば自動で止める |
| `vehicle_culling` | オン | 視界の外（カメラの後ろや横）にある車両と台車を描かない。RTMは車両に対してMinecraftの視界の判定を切っているので、描画距離の中の車両をすべて毎フレーム描いている。判定は、モデル全体が収まる箱を車両と同じ向きに回したもの（灯火が点いているときはヘッドライトの光も含める）で行うので、画面に映るものは省かない。OptiFineとAngelicaのシェーダーを使っている間は働かない。SwanSongのシェーダーでは、影を描くときはSwanSongの影の範囲の判定を使い、カメラに映る場所へ影を落とさない車両だけを省く（カメラの外でも、影が映る車両は描く） |
| `script_replay` | オン | `settings` の `script_replay_distance`（既定48ブロック）より遠い車両は、描画スクリプトを40msに1回（その2倍より遠ければ66msに1回）だけ動かし、間のフレームは前回の描画をそのまま再生する。車両そのものの位置は毎フレーム動くので、遅れて見えるのは扉・パンタグラフ・車輪などの動きだけ。表示リストを自分で作るスクリプトは対象にしない。シェーダーを使っている間は働かない |
| `fast_texture` | オン | RTMのモデルのテクスチャを、Minecraftの標準の読み込み（ImageIO）より約3倍速い自前の処理で読む。画素は標準の読み込みと同じ。対応していない形のPNG（グレー、16ビット、インターレース）は標準の読み込みを使う。シェーダーを使っている間は働かない |
| `async_texture` | オン | 初めて見る車両と台車のテクスチャを裏のスレッドで展開する。テクスチャの読み込みでゲームが止まる代わりに、その車両は数フレーム遅れて現れる。シェーダーを使っている間は働かない |
| `fast_te_list` | オン | 区画（16×16×16）を作り直すたびに、画面に描く装置の一覧を頭から全部たどっていた処理を、消す物がないときは飛ばす。RTMの装置が数千ある所で、チャンクの更新が入ったときの重さを減らす。クライアントだけ |
| `signal_redraw` | オン | 信号機のデータを受け取ったとき、区画の作り直しを、区画に描かれる部分（元のブロック・向き・モデル）が変わったときだけにする。信号の強さの変化はRTMが毎フレーム描くので、作り直しは要らない。クライアントだけ |
| `login_packet_guard` | オン | ログイン中（ワールドを受け取る前）に届いたRTMのパケット（音・大型レール・電線）で、接続を切られないようにする。クライアントだけ |
| `vehicle_render_distance` | オン | 列車などの車両を、`settings` の `vehicle_render_distance`（既定1024ブロック、0でMinecraftと同じ約140ブロック）まで描く。サーバーが送ってくる範囲より遠くは届かない。クライアントだけ |
| `fix_script_init` | オン | パックを並列で読み込むときに、スクリプトの準備が同時に走ってForgeのクラスの読み込みが壊れ、NoClassDefFoundErrorで落ちることがあるのを直す。古いJava 8（ランチャーに付いてくる1.8.0_51など）では、パックの読み込み中のスクリプトを1本ずつ動かす（同時に動かすと固まることがあるため） |
| `fix_formation_chunk` | オン | 再起動で列車が消える不具合を直す。列車と台車は先頭車がまとめて動かすので、所属するチャンクが位置に追いつかないまま保存されることがあり、Cauldron系のサーバー（Mohistなど）が読み込みのときに消していた。サーバーに入れる |
| `fix_seat_dup` | オン | ワールドを読み込むたびに、車両の同じ位置の座席が増えていく不具合を直す。サーバーに入れる |
| `fix_formation_id` | オン | 同じ瞬間にできた編成のIDが重なり、保存の後で別の編成と混ざる不具合を直す。サーバーに入れる |
| `chunk_force_skip` | オン | チャンクローダーを入れた列車と無線の信号変換器が、毎tickチャンクの強制読み込みをやり直していたのを、読み込むチャンクが変わったときだけにする。サーバーに入れる |
| `rail_base_no_tick` | オン | 大型レールの中心以外のブロックを、サーバーのtickの巡回から外す（サーバーでは何もしていなかった）。サーバーに入れる |
| `script_missing_once` | オン | パックのスクリプトに無い関数をRTMが毎tick呼ぶとき、例外をログに出し続けていたのを、1回だけにする |
| `vehicle_part_tick` | オン | 座席など車両に付いた部品の毎tickの処理を減らす（車両が止まっている間は位置を計算しない、水・溶岩などの判定をしない、親の車両が見つからないときは1秒に1回だけ探す）。サーバーに入れる |
| `vehicle_packets` | オン | 列車と台車の位置パケットを、サーバーの全員ではなく、その車両が見えている人にだけ、位置が変わったときだけ送る（100tickに1回は送る）。車両に付いている座席の位置は送らない（プレイヤーの側で車両から計算している）。サーバーに入れる |
| `formation_send_align` | オン | 同じ編成の車両と台車の位置を同じtickに送る。サーバーが20TPSを切ったとき、連結面がめり込んだり離れたりして見えるのを防ぐ。サーバーが遅れている間は早めに送り、編成ごと止まって見えないようにする。サーバーに入れる |
| `train_smooth` | オン | 高速で走る編成の連結面のめり込みと離れを直す。走っている車両が、データの送り直し（だれかの視界に入るたびに起きる）で数ブロック先へ飛ぶのを止め、編成の全車両を同じtickに、同じ時刻の位置へ寄せる。クライアントに入れる |
| `bogie_search` | オン | 後ろの台車のレール上の位置探しで、近くなり得ない点を飛ばす（全部の点を調べたときと同じ点を選ぶ）。車両が見つからない台車は、2秒たったあとは1秒に1回だけ車両を探す。サーバーに入れる |
| `bogie_collide_filter` | オン | 走っている台車が毎tick周りのエンティティを探すとき、相手にするもの（台車・車止め・生き物）だけを集める。座席や車体を集めてから読み飛ばしていた分を省く。集める順番は元と同じなので、連結や衝突は変わらない（G1）。サーバーに入れる |
| `bogie_light_tick` | オン | 車両に付いている台車は、水・溶岩・火・ポータルの判定をしない（座席の`vehicle_part_tick`と同じ）。台車が水や溶岩に入っても、しぶきや炎は出なくなる（G1）。サーバーに入れる |
| `ride_resync` | オン | 列車からの振り落とし（自分の画面でだけ乗る状態が外れ、スニークすると戻る）を防ぐ。サーバーが座席や列車を出し直したとき、乗っている本人にも「乗っている」と送り直す。乗っている本人に対しては、座席や列車の追跡を外さない。サーバーに入れる |
| `rail_preload` | オン | チャンクローダーを入れて走る編成の約10秒先までを、レールに沿って裏で読み込み、通り過ぎるまで確保する。レールが通るチャンクとレールの中心のチャンクだけで、横には広げない。まだ作られていないチャンクは作らない。確保は保存しない。サーバーに入れる |
| `train_sleep` | オン | 5秒以上止まっていて、運転している人がいなく、近く（`train_sleep_distance`、既定64ブロック）にプレイヤーがいない編成は、車両の更新を1秒に1回だけにする（H2）。速さ・ノッチ・車両の状態（扉・灯火・チャンクローダーなど）・組み方が変わる、人が乗る、プレイヤーが近づくと、すぐに毎tickに戻す。位置や値は変えないので、ほかのMODからは今までどおりに見える。サーバーに入れる |
| `chunk_hash_mix` | オン | Minecraftが読み込まれたチャンクを入れておく表で、チャンクの振り分けが大きく偏っていた（座標のxとzのXORで振り分けるため）のを直す。プレイヤーが散らばって読み込まれる範囲が広いほど、ブロックを読むたび・エンティティを更新するたびの表を引く手間が減る。表の中身と結果は変わらない。サーバーとクライアントに入れる |
| `chunk_send_lookup` | オン | プレイヤーにチャンクを1つ送るたびに、Minecraftがワールドの全エンティティから「そのチャンクにいるもの」を探していたのを、チャンクが持つ一覧から引くようにする。人が動き回り、車両や座席が多いほど効く。見えるものは変わらない。サーバーに入れる |
| `chunk_loader_narrow` | オン | 列車のチャンクローダーが確保するのを、1両ごとに自分のチャンクと通ってきたチャンク（合わせて設定の数まで）にする。元は周りのチャンクのどれかが確保され、サーバーを開き直したあとは1両ごとに周り25個が確保されたままになっていた。`chunk_force_skip` がオンのときだけ働く。サーバーに入れる |
| `block_tick_edge` | オン | 確保されたチャンクの端の草や菌糸が、広がる先を調べるために隣のチャンクを読み込むのをやめる（草はそこへは広がらない）。周りが読み込まれている所では変わらない。サーバーに入れる |
| `te_no_tick` | オン | 何もしない装置（効果のブロック、モデル名の入った電柱）を、毎tick更新する一覧に入れない。サーバーに入れる |
| `signal_notify` | オン | 信号機の強さを、毎tickの処理で前に知らせた強さと違うときだけ知らせる（Signal Controllerなどが1tickに2回書いても、変わらなければ送らない）。サーバーに入れる |
| `datamap_skip_same` | オン | DataMapに同じ値を書き直したときは送り直さない。プレイヤーの側からは、サーバーにある値と同じなら送らず、同じ値は1秒に1回まで |
| `protection_login_self` | オン | ログインしたときの保護データを、ログインした人にだけ送る（元は接続している全員へ送り直していた）。サーバーに入れる |
| `tracking_mask` | オン | 車両を追跡しているかを、まず64ビットの目印で確かめ、一覧を引く回数を減らす。サーバーに入れる |
| `train_nbt_watcher` | オン | 列車のデータを、列車を見え始めた人にだけ送る（10tick後と40tick後に送り直す）。サーバーに入れる |
| `fix_rail_section_order` | オン | チャンクにまたがるレールを置くとき、区間の中心を先に置く（元は位置によって、置いたレールがまとめて消えた）。サーバーに入れる |
| `pack_digest_cache` | オン | パックのzipとjarのSHA-1を、大きさと更新時刻が同じなら計算し直さない（`fixrtm-cache/xenon-pack-digests.txt`） |
| `file_listing_cache` | オン | mods以下のファイルとzipの中身の一覧を、起動の間使い回す（元はパックの種類ごとに7回たどり直していた） |
| `archive_index` | オン | パックのzipの中のファイルを、zipごとの名前の表から引く（選ぶファイルは同じ） |
| `sound_zip_index` | オン | 音のzipの中のファイルを、zipごとに覚えた並びから引く（選ぶファイルは同じ）。プレイヤーの側だけ |
| `rail_redraw` | オン | 大型レールが区画の描き直しを頼むとき（クライアントで初めてレールの中心が見つかったとき、レールの中心がデータを受け取るたび）、そのブロックが前に描いたときと同じ見た目（下のブロック・高さ・4隅の高さ）なら頼まない。空気のブロックにも頼まない。大型レールの多い場所でチャンクが読み込まれるときのFPSの落ち込みを減らす。クライアントだけ |
| `multipart_light` | オン | ForgeMultipart（ProjectRedなどの土台）の部品のデータを受け取ったとき、部品が入る前に明るさを計算し直して、光る部品の周りの明るさを消しては付け直す無駄を省く。明かりの多い場所で、サーバーに入った直後に何十秒も止まるのを防ぐ。明るさはサーバーから届いたままになる。クライアントだけ。ForgeMultipartがなければ何もしない |
| `ride_watch` | オン | 列車からの振り落としを調べるための記録。RTMの座席・床・車両に乗っている間に、乗っている状態が乱れた瞬間（座席から列車が見つからない、プレイヤーが座席から離れた、走っている列車が更新されない・位置が届かない、スニークせずに降りた）を、座標と直前のパケットと一緒にログ（`[ride_watch]`）に出し、チャットで1回知らせる。動きは変えない。クライアントだけ |
| `load_guard` | オン | パックのモデルが1つ読み込めないとき（スクリプトが入っていないMODを参照しているなど）、ゲームを止めずにそのモデルだけ飛ばす（C1）。飛ばしたモデルはログと、ワールドに入ったときのチャットで知らせる |
| `render_guard` | オン | 描画スクリプトやレールの描画でエラーが出ても、ゲームを落とさずに、失敗した物（車両1両・レール1本など）の描画を10秒止める。3回失敗したら、再起動まで止めたままにする（C1）。ログと、モデルごとに1回チャットで知らせる |
| `tick_guard` | オン | RTMの車両・台車・設置物やレール・信号・架線などの毎tickの更新でエラーが出ても、サーバー（シングルプレイではゲーム）を落とさずに、失敗した物の更新を10秒止める。3回失敗したら、再起動まで止めたままにする（C1）。物とセーブデータは消さない。ログと、オンラインのOPに1回チャットで知らせる |
| `tick_profile` | オン | OP用のコマンド `/xenon profile [秒数|stop]` を足す（H1）。指定した秒数（既定30秒、最大600秒）のあいだ、RTMの物の更新が1tickのうちどれだけ時間を使ったかを種類ごとに測り、いちばん重かった場所の座標と一緒に、サーバーのログとチャットに出す。Minecraftの追跡（誰にどのエンティティを見せるか）の時間も分けて出す。測っていない間は負担がない |
| `memory_guard` | オン | ガベージコレクションのあとでもヒープが `settings` の `memory_warn_percent`（既定90%）以上埋まっていたら、ログとチャットで知らせる（10分に1回まで）。挙動は変えない |
| `skip_init_copy` | オン | 描画スクリプトがモデルに触れないとき、スクリプトの準備の前のモデルの複製を省く（A9b）。`settings` の `verify_skip_init_copy` を `true` にすると、省かずに判断が正しいかだけを確かめてログに出す |
| `parallel_load` | オン | パックを複数のスレッドで読み込む（A2）。スレッド数は `settings` の `load_threads`（0なら「コア数−1」）。RTMの「ModelPack load speed」が2（既定）のときだけ効く |
| `fix_model_init_race` | オン | 複数スレッドで読み込むと、台車など共有のモデルが表示されなくなることがある不具合を直す（C2）。`parallel_load` に必要 |
| `profile` | オフ | 計測用。読み込みの内訳と、ゲーム中のフレーム時間・RTMの描画時間・チャンクの作り直し（作り直した区画の数と時間、作り直しを頼んだブロックとコード）をログに出す |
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

### 負荷試験用のMOD（rtmloadtest）

サーバー側の改善の効果を測るための、試験用のMODです。偽のプレイヤーや多数の編成を用意して、tickの時間を測ります。本MODのjarには入らず、配布もしません。試験用のサーバーにだけ入れてください。

```bash
./gradlew reobfLoadTestJar
```

`build/libs/rtm-loadtest-0.1.jar` ができます。サーバーのコンソールかOPの権限で `/rtmlt` を使います。

## 問い合わせ

不具合の報告は [GitHubのIssues](https://github.com/thesilver0913/project-xenon/issues) へお願いします。そのほかの問い合わせは、渡瀬裕貴（X: [@yuuki_watase](https://x.com/yuuki_watase)）までお願いします。

## ライセンス

[MIT](LICENSE)。© 2026 葛城ひなた

伯方サーバーの管理者 Nishi0622 さんのフォーク [rtm-multithreaded](https://github.com/Nishi0622/rtm-multithreaded) のうち、Nishi0622 さんが書いた部分を、許可を得てMITで取り込んでいます（負荷試験用のMODなど）。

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
- It is not meant to be used together with CrossTie; install only one of the two. If both are installed, Project Xenon turns off the overlapping features and logs a warning.
- Tested together with Angelica 2.2.52, Hodgepodge 2.8.23 and ArchaicFix 0.8.2 (vehicles look the same and every feature works). Angelica needs UniMixins 0.1.23+ and GTNHLib 0.11.19+, and cannot be used with OptiFine.
- While an OptiFine or Angelica shader pack is in use, the rendering features turn themselves off.
- With some packs, render scripts may behave differently. In that case, add the pack to the exclusion list.
- Custom rendering (such as GPU skinning) falls back to the original rendering when a shader pack is in use or the GPU lacks support, so results vary by environment.
- The world data format is not changed. You can remove this mod and still open the same world.
- Before reporting a bug, check whether it still happens without this mod. Please do not report issues caused by this mod to the authors of KaizPatchX or other mods.
- This mod is unofficial and not affiliated with the authors of KaizPatchX or RTM.
- Keep `-Xmx` at least about 4 GB below your PC's physical memory. Graphics drivers, textures and OpenGL display lists use memory outside the Java heap; a too large heap can starve them and crash inside the driver (only an `hs_err_pid*.log` is left).

### Contact

Please report bugs on [GitHub Issues](https://github.com/thesilver0913/project-xenon/issues). For other inquiries, contact Yuuki Watase (X: [@yuuki_watase](https://x.com/yuuki_watase)).

### License

MIT. © 2026 Katsuragi Hinata

Parts written by Nishi0622 for the fork [rtm-multithreaded](https://github.com/Nishi0622/rtm-multithreaded) are included under MIT with permission.
