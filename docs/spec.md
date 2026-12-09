# Project Xenon 仕様書

RTM 1.7.10（KaizPatchX）改善パッチMOD。最終更新：2026-12-09

## 概要と目的

Minecraft 1.7.10のKaizPatchX（RTM）に追加で入れるパッチMODを作り、起動の遅さ・描画の重さ・不具合とクラッシュの3点を直す。パックやワールド、信号系MODはそのまま使えることを最優先にする。

- 名前：Project Xenon（リポジトリは Documents\GitHub\rtm-xenon）
- 仕様の正本：このファイル（`docs/spec.md`）。Claudeのドキュメント「RTM 1.7.10 改善パッチMOD 仕様書」は2026-12-09時点の写し
- 利用者：今あるRTM 1.7.10のワールドとパックで遊び続けたい人。自分のサーバーが最初の利用者
- JapanTrainOperation（JTO）との関係：JTOは26.3以降向けで1.7.10では動かさない。本MODは今の1.7.10環境を延命する別プロジェクト。ただし、JTO DevKitで確かめた読み込み・描画の計測と手法をそのまま使う

JTOが完成するまでの間も1.7.10で快適に遊べるようにし、あわせてJTOで考えた最適化を実機で試す場にもする。

## 基本方針

KaizPatchXの本体には手を入れず、Mixinで必要な箇所だけを差し替える。どの機能も設定で個別に切れるようにし、外せば元のRTMに戻る状態を保つ。

- **形**：追加MOD。KaizPatchXの jar は書き換えず、配布もしない
- **ライセンス**：MIT。KaizPatchX（LGPLv3）とCrossTie（LGPLv3）は読んで挙動を確かめるだけで、コードは写さない。JTOと同じ扱い
- **ワールドとパックの互換**：セーブデータの形式は変えない。本MODを外しても同じワールドが開けること
- **サーバーとクライアント**：描画と読み込みの機能はクライアントだけで効く。同期や処理の修正はサーバー側にも入れる。片側だけでも起動はできること
- **既存の最適化MODとの共存**：CrossTieと同じ箇所は差し替えない。同じ処理に触れる機能は、CrossTieを検出したら自動で止める

[CrossTie](https://moddex.gg/mod/crosstie)はすでにRTM向けの遠くの車両を描かない処理、更新回数の削減、Angelicaとの相性修正などを持つ。本MODはそこと重ならない読み込みの高速化、まとめ描き、不具合修正を中心にする。

## 対象環境と併用MOD

対象はForge 10.13.4.1614＋Java 8＋KaizPatchXの組み合わせ1つに絞る。本家RTMだけの環境は対象外とする。

| 区分 | 対象 | 扱い |
| --- | --- | --- |
| 本体 | Minecraft 1.7.10、Forge 10.13.4.1614、Java 8 | 必須 |
| RTM | [KaizPatchX](https://github.com/Kai-Z-JP/KaizPatchX)（NGTLib・RTM・MCTEをまとめたもの） | 必須。対応する版は1.10.4 |
| Mixinローダー | [UniMixins](https://modrinth.com/mod/unimixins) 0.3.1以降 | 必須。CrossTieと同じものにそろえる |
| 信号系 | Signal Controller、ATSAssist、RTM Addon | 併用できること。差し替えた処理の呼び出し結果を変えない |
| 運行管理 | WebCTC、IFTTT | 併用できること。列車・信号の状態の読み出し方を変えない |
| 最適化・描画 | CrossTie、Angelica | 併用できること。重なる機能は自分の側を止める |

### 未決事項

- 自分のサーバーで使っているMODの一覧（併用の確認に使う）

## 実現方式

差し替えはUniMixins経由のMixinで書き、ASMの直接書き換えは使わない。Mixinのほうが差し替え点が読みやすく、他のMODとぶつかったときに原因を追いやすい。

| 方式 | 長所 | 短所 | 判断 |
| --- | --- | --- | --- |
| Mixin（UniMixins） | 差し替え点が注釈で明示される。クラッシュ報告にMixin名が出る。CrossTieと同じ土台 | UniMixinsが必須になる | 採用 |
| ASM（coremod） | 依存が増えない | 書き換えが読みにくく、他のcoremodと衝突しやすい | 使わない |
| リフレクションで置き換え | 導入が簡単 | 遅く、差し替えられる範囲が狭い | 設定の読み書きなど補助だけ |

### 差し替え点の選び方

1. KaizPatchXのソースを読み、処理の入口になるメソッドを決める（クラス名とメソッド名を一覧にして記録）
2. MixinはKaizPatchXのクラスに対して書き、Minecraft本体のクラスにはできるだけ書かない
3. 1つの機能を1つのMixin設定ファイルにまとめ、設定で機能を切ったときはその設定ごと読み込まない
4. `@Overwrite`は使わず、`@Inject`と`@Redirect`、MixinExtrasの`@WrapOperation`で済ませる（他のMODの差し替えを潰さないため）
5. CrossTieが差し替えているメソッドは一覧にしておき、同じメソッドには書かない

## 機能A 読み込みの高速化

パックの解析結果をキャッシュし、並列で読み込む。JTO DevKitでは20パック相当で、4.2秒（1本ずつテキスト解析）が0.23秒（キャッシュ＋並列、2コア）になった。本MODはこれを実機のKaizPatchXに当てはめる。

### やること

- **A1 モデルのキャッシュ**：MQO・OBJを解析した結果（頂点・面・部品名）をバイナリで保存し、次回からはそれを読む
- **A2 並列読み込み**：パックのJSONとモデルの解析を複数のスレッドで行う。テクスチャや描画リストの作成などOpenGLを使う部分だけはメインスレッドに戻す
- **A3 スクリプトの事前コンパイル**：描画スクリプトを同じ内容ごとに1回だけコンパイルし、使い回す（同じスクリプトを使う車両が多いため）
- **A4 必要になってから読む（任意）**：起動時は設定だけ読み、モデルはその車両やレールを初めて描くときに読む。初回表示で一瞬引っかかるので、既定はオフ

### キャッシュの仕様

| 項目 | 内容 |
| --- | --- |
| 置き場所 | `.minecraft/cache/本MOD名/`（パックのフォルダには書かない） |
| 作り直す条件 | パック内のファイルのハッシュ、本MODの版、KaizPatchXの版のどれかが変わったとき |
| 壊れていたとき | そのファイルだけ捨て、元のテキスト解析に戻る |
| 配布 | キャッシュは各自のPCで作る。パック作者の許可なく配布できないため、共有はしない |

### 完了の条件

- 自分のサーバーのパック一式で、キャッシュがあるときの起動時間（タイトル画面が出るまで）が導入前の半分以下
- 車両・レール・信号機などの見た目が導入前と同じ（スクリーンショットで比べる）

### 拡張：事前焼き込みと裏での読み込み

- **A5 動かない部品の合体**：描画スクリプトを扉・パンタグラフ・灯火などの状態を変えて何通りか試しに動かし、行列が変わらない部品を見分ける。車体・床下機器のような動かない部品は焼き込み時に1つのモデルに合体し、毎フレーム描き分けるのは動く部品だけにする。F1の骨の数も減る
- **A6 GPUがそのまま読める形での保存**：A1のキャッシュに、頂点の並べ替え（D2）、遠距離用の簡略モデル（D3）、インポスター画像（F4）、スムージング済みの法線まで焼いておく。起動時はファイルを読んでGPUに送るだけにする
- **A7 GPUへの転送も裏で行う**：LWJGL2の共有コンテキスト（SharedDrawable）でワーカースレッドからVBOを作る。A2の「OpenGLの部分はメインスレッドに戻す」制約をなくす
- **A8 タイトル画面のあとも読み込みを続ける**：アイテムやブロックの登録に必要な分だけ起動時に読み、モデル本体はタイトル画面の裏で読み続ける。読み終わる前に出てきた車両は簡易表示（または簡略モデル）で代わりに描く

陰影（AO）の焼き込みは見た目が変わるため、入れるとしても既定ではオフにする。A5の判定は時刻や乱数で動くスクリプトで外れることがあるため、B1と同じ除外リストで個別に切れるようにする。

## 機能B 描画の軽量化

車両の描画で、スクリプトの実行回数と描画命令の数を減らす。遠くの物を描かない処理はCrossTieに任せ、本MODでは扱わない。

JTO DevKitで50両を並べた計測では、次の効果が出ている。

| 項目 | 導入前 | 導入後 | 手法 |
| --- | --- | --- | --- |
| スクリプトのCPU時間（1フレーム） | 3.4ms | 0.4ms | B1 描画の記録の使い回し |
| 描画命令の数 | 3,860 | 490（車両ごと）→44（形式ごと） | B2 まとめ描き |
| 発光のための描き直し | 車体3回（三角形540万個） | 4割近く減る見込み | B3 光らない面を省く |

### やること

- **B1 描画の記録の使い回し**：描画スクリプトが出した部品ごとの変形を記録し、扉・パンタグラフ・灯火などスクリプトが読む状態が変わらなければ次のフレームも記録を使う。状態が変わったときと、一定間隔（既定は数フレームに1回）だけスクリプトを実行する
- **B2 まとめ描き**：同じ形式の車両は位置だけ変えて1回の命令で描く。GPUが対応していないときや、シェーダーを入れているときは、車両ごとの描画リストに切り替える
- **B3 光らない面を省く**：発光部品の描き直しでは、発光する面を含む部品だけを描く

### 守ること

- 見た目は導入前と同じにする。スクリプトの挙動が変わるパックは、設定で個別にB1を切れるようにする（除外リスト）
- スクリプトが時刻や乱数など、状態以外のものを読んでいるときはB1を自動で切る（判定方法は実装で詳しく決める）
- Angelicaやシェーダーを使う環境では、B2を既定で切る

### 完了の条件

- 10両×5編成を駅に並べた場面で、FPSが導入前の1.5倍以上（数値は実機で測ってから見直す）

## 機能C 不具合・クラッシュ対策

クラッシュを防ぐ守りの処理を先に入れ、そのあと個別の不具合を直す。直した内容はKaizPatchX本家にも報告し、取り込まれたら本MODの側は外す。

### C1 クラッシュさせない処理

- 描画スクリプトで例外が出たら、その車両や設置物だけ描画を止めてログに出す（ゲームは落とさない）
- 壊れたレールや見つからないパックを参照したときは、空の扱いにして読み込みを続ける
- 止めた対象はチャットとログに1回だけ知らせる（毎フレーム出さない）

### C2 直す候補

[KaizPatchXの未解決issue](https://github.com/Kai-Z-JP/KaizPatchX/issues)（2026-12時点で44件）から、レールと走行に関わるものを候補にした。自分のサーバーで起きているものを優先する。

| issue | 内容 | 種類 |
| --- | --- | --- |
| #535 | 特定のマーカー配置で分岐レールが作れない | 敷設 |
| #534 | 自由端点レールで低速のときにレールを乗り移れない | 走行 |
| #526 | まれに一部の線路が90度回って描かれる | 描画 |
| #524 | 交差する2本のレールで中心座標が重なるとレールが壊れる | データ |
| #433 | シングルスリップを走れない | 走行 |
| #387 | カントの不具合 | 走行・描画 |
| #363 | 両開き分岐器の描画が反転することがある | 描画 |

Angelicaのシェーダーでモデルが崩れる件（#525）はCrossTieの守備範囲と重なるため、先に向こうで直るか確かめる。

### C3 自分のサーバーの不具合を集める

- クラッシュレポートと`fml-client-latest.log`を集め、原因の場所ごとに一覧にする
- 再現できたものは手順をこの仕様書に書き、C2の表に足す

## 機能D 計算の最適化（論文の手法）

論文で効果が確かめられた手法のうち、1.7.10とJava 8の範囲で使えるものを当てはめる。どれもKaizPatchXの今の処理を読んでから効果を見積もり、効果が小さいものは見送る。

| 番号 | 手法（出典） | 当てはめ先 | 期待する効果 | 難しさ |
| --- | --- | --- | --- | --- |
| D1 | 文字列からの高速な数値変換（Lemire 2021「Number Parsing at a Gigabyte per Second」、Eisel-Lemire法） | 機能Aの初回解析。MQO・OBJの座標の読み取り | キャッシュがない初回の起動が速くなる | 低 |
| D2 | 頂点キャッシュ向けの面の並べ替え（Forsyth 2006「Linear-Speed Vertex Cache Optimisation」） | 機能Aのキャッシュ作成時にモデルの面を並べ替える | GPUの頂点処理が減る。見た目は変わらない | 低 |
| D3 | 二次誤差による形の簡略化（Garland・Heckbert 1997「Surface Simplification Using Quadric Error Metrics」） | キャッシュ作成時に車両の簡略モデルを作り、遠くの車両に使う | 長編成を並べたときの三角形数が減る | 中 |
| D4 | ベジェ曲線の弧長を数値積分で求める表（ガウス・ルジャンドル求積＋ニュートン法） | レール上の位置から座標・向きを求める処理 | 走行と描画の位置計算が軽くなり、細かい段差も減る | 中 |
| D5 | 空間ハッシュによる近傍探索（Teschner ほか 2003「Optimized Spatial Hashing for Collision Detection of Deformable Objects」） | 列車がいるレール、架線・信号の探索 | 線路が多いワールドでのサーバー負荷が減る | 中 |
| D6 | 補間と推測航法による位置同期（ゲームの通信で一般的な手法） | サーバーから届く列車の位置の補間 | カクつきとずれが減り、送るパケットも減らせる | 高 |
| D7 | 階層Zバッファによる隠れた物の省略（Greene ほか 1993「Hierarchical Z-Buffer Visibility」） | トンネルや建物の陰にいる車両 | 都市部での描画が軽くなる | 高 |

### 進め方

- 先にD1とD2から入れる。キャッシュを作るときに1回だけ行う処理なので、実行中の挙動を変えず安全
- D3〜D5は、JTO DevKitで効果を測ってから入れる。D4はJTOのレールの計算にもそのまま使える
- D6はCrossTieの速度同期と重なるので、範囲を確かめてから決める。D7はGPUの対応状況に左右されるため最後にする

## 機能E 本体描画への関与

Minecraft本体の描画のうち、RTMの車両・レール・信号機が通る道筋だけを最適化する。地形（チャンク）の描画はAngelicaやBeddiumに任せ、本MODでは書き直さない。

### 関わる範囲

| 番号 | 対象 | やること |
| --- | --- | --- |
| E1 | TileEntityの描画の呼び出し | RTMのレール・信号機など、TileEntityとして描かれる物の距離判定・並べ替え・GLの状態の切り替えを軽くする |
| E2 | エンティティの描画ループ | 車両の描画順を形式ごとにまとめ、状態の切り替えを減らす（機能B2の延長） |
| E3 | GLの状態管理 | OpenGLを直接呼ばない。Angelicaが入っていれば、そのGLStateManagerを経由させる |
| E4 | レール設置時の再描画 | レールを置いたり消したりしたときに、周りのチャンクを余計に作り直していないか確かめて減らす |

### 関わらない範囲

- 地形（チャンク）のメッシュ作成と描画：[Angelica](https://www.curseforge.com/minecraft/mc-mods/angelica)と[Beddium](https://www.curseforge.com/minecraft/mc-mods/beddium)が担う
- シェーダー、空・雲・パーティクルなど、RTMと関係のない描画

### 守ること

- E1〜E4は機能ごとに設定で切れるようにする
- Angelica、Beddium、OptiFine、FalseTweaksを検出したら、同じ処理に触れる機能は自動で止め、ログに理由を出す
- `@Overwrite`は使わない（他のMODの差し替えを潰さないため）

## 機能F 独自の描画高速化

RTMの車両描画の作り方そのものを、AAAゲームの手法に置き換える。中心はF1（部品の動きをGPUのスキニングで処理）とF2（行列計算をJava側でまとめ、別スレッドで行う）。CrossTieとAngelicaが公開している機能には含まれていない（着手前にコードで重なりを確かめる）。

| 番号 | 手法 | 内容 | 優先 |
| --- | --- | --- | --- |
| F1 | GPUスキニング | 扉・パンタグラフ・台車などの部品を「骨」として扱う。形式ごとにモデルを1つにまとめ、車両ごとに骨の行列だけを送る。部品ごとの `glPushMatrix`／`glRotatef` の呼び出しをなくす | 高 |
| F2 | 行列計算のまとめ処理と並列化 | 部品の行列をJava側の4×4行列で計算し、1フレーム分を1回でGPUに送る。次のフレームの計算をワーカースレッドで先に進める | 高 |
| F3 | レールのGPU変形 | 直線のレールモデルを1つだけ持ち、ベジェ曲線に沿った変形は頂点シェーダーで行う。CrossTieのレール描画の改善と重ならないか先に確かめる | 中 |
| F4 | インポスター | 車両を複数の角度から画像に焼き、遠くでは板1枚で描く。描画を打ち切る距離の外でも長い編成が見える | 中 |
| F5 | 動きの更新の間引き | 距離に応じて扉・パンタグラフなどの更新頻度を下げる | 低 |
| F6 | ドライバーの手間を減らす描き方（AZDO） | GPUが対応していれば、永続的に割り当てたバッファと、まとめて命令を出す描画（multi-draw indirect）を使う | 中 |

### F7 OpenGLのドライバーが遅い問題への対策

遅さの原因の多くはGPUではなく、OpenGLのドライバーと古い描き方にある。小さな描画命令を大量に1本のスレッドから出す使い方は、ドライバーの負担が特に大きい。対策は3段階で考える。

1. **OpenGLのまま、ドライバーの仕事を減らす**（本命）：F1・F2・F6で描画命令と状態の切り替えを数十分の一にする。どのGPUでも効き、追加の前提もいらない
2. **描画の準備をOpenGLのスレッドから外す**：行列計算・並べ替え・バッファの中身作りはワーカースレッドで行い、OpenGLのスレッドは送るだけにする
3. **OpenGL以外の経路（研究扱い）**：Angelicaは状態管理（glsm）の下にLWJGL3やSDL GPU、MoltenVKの描画経路を作り始めている。将来はその経路に乗るのが現実的で、自前でVulkanを組み込むことはしない

### 守ること

- F1・F3・F4は自前のシェーダーを使う。AngelicaやOptiFineのシェーダーパックを検出したら、従来の描き方に自動で戻す
- どの手法も、GPUが必要な機能に対応していないときは従来の描き方に戻す
- 見た目は従来の描き方と同じにする（検証方法の画素比較で確かめる）

## 機能G エンティティの負担軽減

RTMは車両1両ごと、台車1つごとに別々のエンティティとして扱う。10両編成なら車体10＋台車20で30個のエンティティになり、それぞれが毎tickの更新・当たり判定・通信を個別に行う。本MODでは、セーブデータの形式を変えずに、この処理を「編成単位」にまとめる。

| 番号 | 対象 | やること |
| --- | --- | --- |
| G1 | 台車の更新 | 台車の位置と向きは親の車体から求め、台車自身の重い処理（周囲の検索、ブロックとの当たり判定）を省く |
| G2 | 編成の更新 | 速度や位置の計算を先頭車で1回だけ行い、残りの車両はその結果をレールに沿って当てはめる |
| G3 | 当たり判定 | 同じ編成の車両同士・台車同士の当たり判定を省く。周囲のエンティティ探しは空間ハッシュ（D5）を使う |
| G4 | 通信 | 後続車と台車の位置は毎回送らず、クライアント側で先頭車の位置とレールの形から組み立てる（D6と組み合わせる） |
| G5 | 描画 | 台車は親の車体と一緒に描き、エンティティごとの描画の呼び出しを減らす（E2・F1と組み合わせる） |

### 守ること

- エンティティそのものは消さない。台車や車両をエンティティでなくすとセーブデータの形式が変わり、本MODを外せなくなるため。完全な作り直しはJTOの側で行う
- 信号系MOD・WebCTC・IFTTTが読む車両の値（位置・速度・編成）は、従来と同じ値を返す
- CrossTieがエンティティの更新頻度を下げているので、重なる部分は先に確かめる

### 完了の条件

- 10両×5編成を走らせた状態で、サーバーの1tickあたりの処理時間が導入前の半分以下（数値は実機で測ってから見直す）

## 機能H サーバー負荷の軽減

サーバー側は「測ってから直す」を徹底する。先にRTM専用の計測機能（H1）を入れ、重いと分かったものから手を付ける。

| 番号 | 対象 | やること |
| --- | --- | --- |
| H1 | 計測 | `/xenon profile`などのコマンドで、編成・台車・レール・信号・架線・スクリプトごとの1tickあたりの処理時間と、重い場所の座標を出す |
| H2 | 停車中の編成の休止 | 物理エンジンの「スリープ」と同じ考え方で、速度ゼロで操作もない編成は更新を止める。運転操作・連結・信号の変化・プレイヤーの乗車で起こす。車庫や駅に停めたままの編成が多いほど効く |
| H3 | 今いるレールの記憶 | 台車ごとに今いるレールと曲線上の位置を覚えておき、毎tickレールを探し直さない。探すときは空間ハッシュ（D5） |
| H4 | 動かないTileEntityの更新削減 | レール・架線・設置物など、中身が変わらないTileEntityの毎tick処理を、変化があったときだけ動く形にする。信号系MODが読む値は変えない |
| H5 | 列車のチャンク読み込み | 編成ごとにバラバラに持っているチャンクの確保を、編成単位でまとめる。休止中（H2）の編成は周囲を読み込まない（設定で選べる） |
| H6 | 通信の削減 | 休止中の編成は位置を送らない。走行中は先頭車だけ送る（G4）。送る間隔は距離で変える |
| H7 | サーバースクリプト | サーバー側のスクリプトを同じ内容ごとに1回だけコンパイルする（A3のサーバー版） |
| H8 | 保存時の引っかかり | 自動保存のときにレールの形など大きなデータの書き出しが重くなっていないかH1で測る。重ければ、形式を変えずに書き出し方だけ軽くする |

### 守ること

- 休止中の編成も、WebCTC・IFTTT・信号系MODからは従来どおり見えるようにする（位置・速度・編成の値を返す）
- サーバーにだけ入れても、クライアントにだけ入れても動くこと。G4・H6のように通信を変える機能は、両方に入っているときだけ効かせる

## 本番環境の調査結果

本番のクライアント（WhyFi、接続先はhakata.nissy.work）のMODとログを確かめた（2026-12-09）。

| 項目 | 内容 | 仕様への影響 |
| --- | --- | --- |
| KaizPatchX | クライアントは1.9.6（src1.7.10_20200822一体版）、サーバーは1.10.4 | 対応版は1.10.4にする。本番のクライアントも1.10.4に更新してそろえる |
| UniMixins | 0.1.17 | CrossTieは0.3.1以降が前提。本MODもそろえるなら更新が必要 |
| 描画系 | OptiFineの設定とシェーダーパックあり。Angelica・CrossTieは入っていない | B2・F系はOptiFineのシェーダー検出時に従来の描き方へ戻す必要がある |
| Java | 1.8.0_51（ランチャー同梱） | 古い版でも動くことを確かめる |
| 起動時間 | 起動開始からMOD読み込み完了まで約40秒。車両パックのモデル解析は起動時のログに出ていない | 重さは起動時より、ワールドで初めて車両を見たときの引っかかりに出ている可能性がある。A7・A8の優先度を上げ、実機で確かめる |
| パック | 60本近く。sd8200（44MB）・hakatacitypack（36MB）・HC23000（33MB）など大きいものが多い | キャッシュと裏での読み込みの効果が出やすい |
| ログ | パック内の音声ファイルが見つからない警告が大量に出る | Cで「同じ警告は1回だけ出す」ようにするとログが読みやすくなる |
| その他 | Wireless Redstoneのパケット漏れ警告がプレイ中に増え続ける（15分ごとに約100個） | RTMとは別の問題。長時間のプレイで重くなる原因の候補として記録する |

直近のクラッシュレポートはクリエイティブ画面での空アイテムの描画（2026-03）とSecurityCraftの初期化失敗（2025-03）で、RTMが原因のものはなかった。

## 設定と安全策

機能はすべて`config/本MOD名.cfg`で個別にオンオフできる。不具合が出たときは、その機能だけ切れば元のRTMの挙動に戻る。

| 設定 | 既定 | 備考 |
| --- | --- | --- |
| A1 モデルのキャッシュ | オン | キャッシュを消すコマンドも用意する |
| A2 並列読み込み | オン | スレッド数は既定で「CPUコア数−1」 |
| A3 スクリプトの事前コンパイル | オン | |
| A4 必要になってから読む | オフ | |
| B1 描画の記録の使い回し | オン | パックごとの除外リストあり |
| B2 まとめ描き | オン | Angelicaやシェーダーを検出したらオフ |
| B3 光らない面を省く | オン | |
| C1 クラッシュさせない処理 | オン | |
| C2 個別の修正 | 修正ごとにオン | 本家で直った版では自動でオフ |
| D 計算の最適化 | 手法ごとに決める | 実機で確かめるまではオフ |

### 異常時の扱い

- 起動時にKaizPatchXの版を確かめ、対応外の版なら本MODの機能をすべて止め、ログに理由を出す
- 差し替え先のメソッドが見つからないときは、その機能だけ止めて起動を続ける
- クラッシュレポートに、効いている機能の一覧を書き足す

## 検証方法

手法の効果はJTO DevKitで先に測り、実機では同じ場面を導入前と導入後で比べる。見た目が変わっていないことを、速さと同じ重さで確かめる。

| 確かめること | 方法 | 使うもの |
| --- | --- | --- |
| 読み込み時間 | 起動からタイトル画面までを3回測り、中央値を取る。キャッシュなし・ありの両方 | 実機、DevKitのBench |
| 描画の重さ | 10両×5編成を並べた同じ座標・向きでFPSと描画命令数を測る | 実機、DevKitのOptBench |
| 見た目の一致 | 同じ場面のスクリーンショットを画素ごとに比べ、違いを画像で出す | 実機、DevKitの描画 |
| サーバー負荷 | 列車を走らせた状態でTPSと処理時間を測る | 自分のサーバー |
| 併用MOD | Signal Controller、ATSAssist、WebCTC、IFTTT、CrossTieを入れて運行し、信号・分岐・運行管理が導入前と同じに動くか | 自分のサーバー |

パックは改造の許可をもらったものだけを使い、リポジトリには入れない（JTOと同じ扱い）。

## 公開時の説明文に入れる注意事項

配布ページ（CurseForge・Modrinthなど）とREADMEには、次の注意事項を必ず載せる。英語版も用意する。

- 本MODはKaizPatchXの追加MODです。KaizPatchXとUniMixinsが必要です（対応する版を明記する）
- 本MODはRTMの車両・レール・信号機などの描画を軽くします。地形の描画は変更しません。地形も軽くしたい場合は、AngelicaやBeddiumとの併用をおすすめします
- Minecraft本体の描画処理の一部（TileEntityとエンティティの描画）にも手を入れています。他の描画系MODとの組み合わせで表示が崩れたときは、設定で該当する機能を切ってください
- Angelica・Beddium・OptiFine・FalseTweaks・CrossTieを検出した場合、重なる機能は自動で止まります（止まった機能はログで確認できます）
- 一部のパックでは、描画スクリプトの動きが変わることがあります。その場合は除外リストに追加してください
- 独自の描画（GPUスキニングなど）は、シェーダーパックを使っているときやGPUが対応していないときは自動で従来の描き方に戻ります。そのため環境によって効果が変わります
- ワールドのデータ形式は変えません。本MODを外しても同じワールドを開けます
- 不具合を報告するときは、まず本MODを外して再現するか確かめてください。本MOD由来の不具合をKaizPatchXや他のMODの作者に報告しないようお願いします
- 本MODは非公式です。KaizPatchXやRTMの作者とは関係ありません

公開するときのクレジットは活動名「葛城ひなた」（X: @k_hinata_vrc）を使う。

## 進め方と決めてほしいこと

安全で効果が大きい読み込みの高速化から始め、描画、不具合修正、論文の手法の順に進める。

### 決めてほしいこと

- [x] 1. MODの名前：Project Xenonに決定
- [x] 2. ライセンス：MITに決定
- [x] 3. 対応するKaizPatchXの版：1.10.4に決定（hakata.nissy.workのサーバーが1.10.4のため）
- [ ] 4. 自分のサーバーのMOD一覧と、よく起きる不具合（C2の優先順位に使う）
- [ ] 5. 公開するかどうか（場所は Documents\GitHub\rtm-xenon）
- [x] 6. hakata.nissy.workのサーバーへの導入：管理者に頼めば入れられる。機能G・Hは自分のテストサーバーで確かめてから依頼する

### 段階

- [x] 段階0：開発環境（RetroFuturaGradle、UniMixins、KaizPatchXを依存に入れた空のMODが起動する）。2026-12-09完了。記録は下の「段階0の記録」
- [x] 段階1：KaizPatchXの読み込みと描画の処理を読み、差し替え点の一覧を作る。CrossTieの差し替え点も並べる。2026-12-09完了。記録は下の「段階1の記録」
- [ ] 段階2：導入前の計測（起動時間、FPS、TPS、スクリーンショット）
- [ ] 段階3：機能A（A1〜A3）とD1・D2
- [ ] 段階4：機能C1（クラッシュさせない処理）
- [ ] 段階5：機能B（B1→B3→B2の順）
- [ ] 段階6：機能C2（個別の修正）
- [ ] 段階7：D3〜D7をDevKitで測り、効果があるものを入れる。続けて機能E（E3→E1→E2→E4の順）、機能F（F2→F1→F6→F3→F4→F5の順）。機能A5〜A8は段階3のあとに続けて行う。機能G（G1→G3→G2→G5→G4の順）は段階6のあとに行う
- [ ] 段階8：自分のサーバーでの試験運用

## 段階0の記録（2026-12-09）

### ビルド環境

| 項目 | 内容 |
| --- | --- |
| テンプレート | GTNHの[ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)（RetroFuturaGradle、gtnhconvention 2.0.33、Gradle 9.7.1）。ForgeGradle 1.2は使わない |
| Java | Gradleの実行にJDK 25（`gradle/gradle-daemon-jvm.properties`の指定）。コンパイルはJabel（JDK 17で書き、Java 8のバイトコードを出す）。開発用クライアント・サーバーはJava 8 |
| 開発機 | Debian 13（Linux）、メモリ8GB。JDK 8・21・25はTemurinを`~/.local/jdk`に置き、`~/.gradle/gradle.properties`の`org.gradle.java.installations.paths`で指定。JDK 17はGradleが自動で取得 |
| KaizPatchX | `libs/KaizPatchX-1.10.4.jar`（GitHubのリリース。`.gitignore`で除外）を`devOnlyNonPublishable(rfg.deobf(...))`で読む。配布用のjarはSRG名なのでRFGで開発用の名前に戻す |
| KaizPatchXのcoremod | `jp.kaiz.kaizpatch.asm.ModelPackLoader`。開発環境ではクラスパス上のcoremodが自動で読まれないため、`addon.gradle`で`-Dfml.coreMods.load`を渡す |
| UniMixins | `usesMixins = true`でテンプレートが`io.github.legacymoddingmc:unimixins:0.3.1`を自動で入れる |
| 開発用のメモリ | テンプレートの既定は最大6GB。開発機ではGradleと合わせて足りなくなり、PCごと落ちた（2026-12-09）。`addon.gradle`で最大2GBに絞った。パックを入れて計測するときに見直す |

### Mixinの読み込み方

- KaizPatchXのクラスはModと一緒に読まれるため、Mixinは「遅延Mixin」で登録する
- UniMixinsのmixinbooterlegacyモジュールのAPI（`io.github.tox1cozz.mixinbooterlegacy.ILateMixinLoader`と`@LateMixin`）を使う。GTNHMixinsの`ILateMixinLoader`は1つの設定ファイルしか返せないため使わない
- 機能ごとに`mixins.projectxenon.<機能>.json`を持ち、`config.Feature`に並べる。`loader.XenonLateMixins`が全部を返し、設定で切られた機能は`shouldMixinConfigQueue`で`false`を返して設定ファイルごと読み込まない
- 設定はMod初期化より前に要るので、`config.XenonConfig`がForgeの`Configuration`で`config/projectxenon.cfg`を直接読む（1回だけ読み、以降は同じ内容）
- 機能のMixin設定は`"required": false`にした。差し替え先が見つからないときに、その機能だけ止めて起動を続ける扱い（「異常時の扱い」）の詳細は段階1以降で詰める
- テンプレートがマニフェストに`MixinConfigs: mixins.projectxenon.json`を書くため、空の`mixins.projectxenon.json`を置いている（中身のMixinはなし）
- KaizPatchXのメソッドは難読化されていないので、KaizPatchXに当てるMixinは`remap = false`で書く
- ログの文言は英語にした（他のMODの作者がクラッシュレポートを読むため、またWindowsのコンソールの文字コードで化けないため）。コメントとドキュメントは日本語

### 置いたもの

| ファイル | 内容 |
| --- | --- |
| `ProjectXenon.java` | `@Mod`本体。`required-after:RTM`、`acceptableRemoteVersions = "*"`（片側だけでも接続できる）。preInitで機能のオンオフをログに出す |
| `config/Feature.java`・`config/XenonConfig.java` | 機能の一覧と設定の読み込み |
| `loader/XenonLateMixins.java` | 遅延Mixinの登録 |
| `mixins/probe/MixinRTMCore_Probe.java` | 確認用の空のMixin。`RTMCore.preInit`の先頭でログを1行出すだけ（設定項目`probe`、既定オン） |

パッケージは`io.github.thesilver0913.xenon`、modidは`projectxenon`。

### 完了条件の確認結果

| 確かめたこと | 結果 |
| --- | --- |
| 開発用クライアントがKaizPatchX 1.10.4・UniMixinsと一緒に起動する | タイトル画面まで起動（Forgeが15個のModを読み込み）。`[probe] Mixin applied: RTMCore.preInit reached (KaizPatchX 1.10.4)`が出た |
| 開発用サーバーでも同じ | 起動し、同じログが出た |
| 設定で切ると読み込まない | `probe=false`で`Feature 'probe' is disabled in config; skipping mixins.projectxenon.probe.json`が出て、Mixinは当たらなかった |
| 本MODを外しても同じワールドが開ける | 開発用サーバーで作ったワールドを、本MODを除いた複製のビルド（KaizPatchXだけ）で開けた。出たのはFMLの定型の警告`This world was saved with mod projectxenon which appears to be missing`だけ（登録したブロック・アイテムはないので、データの欠けはない） |

ワールドの確認はサーバーで行った。クライアントでの確認は、描画ソフト（llvmpipe）とメモリの制約があるため、段階2の計測環境を作るときにあわせて行う。

## 段階1の記録（2026-12-09）

KaizPatchX 1.10.4（タグ `v1.10.4`）とCrossTie（`62dc15b`、2026-12-08）のソースを読んだ。どちらも読むだけで、コードは写していない。CrossTieの差し替え点の全一覧は [crosstie-targets.md](crosstie-targets.md)。

### 仕様の前提が変わったこと

| 項目 | 分かったこと | 仕様への影響 |
| --- | --- | --- |
| A1 モデルのキャッシュ | KaizPatchXはfixRTM由来のモデルキャッシュをすでに持つ（`fixrtm.model.CachedPolygonModel`、置き場所は`.minecraft/fixrtm-cache`、パックのSHA-1で作り直し）。スクリプトで形を変えたモデルも別に保存する | A1は新しく作らない。段階2でキャッシュが効いているか（命中率と所要時間）を測り、足りない部分（D2の並べ替え、A6の焼き込み）だけを足す |
| A2 並列読み込み | `ModelPackLoadThread.loadModelFromConfig`がJSONの登録を並列に行う。スレッド数は`RTMConfig.loadSpeed`で、既定は「コア数÷3」（最低1）。1は1本、3はwork stealing | A2は「既定のスレッド数を見直す」程度に縮む。CrossTieも`ModelPackLoadSpeedMixin`で同じ箇所を変えている |
| 起動時にやっていること | クライアントでは、モデルセットの登録（`ModelPackManager.registerModelset`）のときに、モデルの読み込み・描画スクリプトのコンパイル・スクリプトの`init()`がすべて行われる。描くときまで遅らせる仕組みはない | A3（スクリプト）とA8（裏での読み込み）が起動時間に効く本命。本番で「初めて車両を見たときの引っかかり」があるなら、原因は表示リストの初回作成（`Parts.render`）の可能性が高い |
| A3 スクリプト | `ScriptUtil.doScript`は呼ぶたびにNashornのエンジンを新しく作り、スクリプト全体を評価する（コンパイル結果を使い回さない）。スクリプトの本文は`ModelPackManager.getScript`がファイル名ごとにキャッシュしている | A3の効果は大きい見込み。ただしCrossTieが`doScript`をASMと`@Overwrite`の両方で置き換えているので、CrossTieがいるときは本MODのA3を止める |
| H3 今いるレールの記憶 | 台車は`currentRailObj`で今いるレールを覚えていて、同じレールなら探し直さない。毎tickの探索は座標からTileEntityを引く処理（`TileEntityLargeRailBase.getRailFromCoordinates`）で、もともと軽い | H3の効果は小さい見込み。代わりに、台車ごとに毎tick呼ぶ`loadChunk`と、周囲のエンティティ探し（`EntityBogie.updateCollision`）を測る |
| G2 編成の更新 | 速度と移動の計算は、先頭車だけが`Formation.updateTrainMovement`で行っている | G2はすでに実装されている部分が多い。段階2で残りの重さを測ってから決める |
| CrossTieのライセンス | GPLv3ではなくLGPLv3（KaizPatchXと同じ形の例外つき） | 表記を直した。読むだけでコードは写さない扱いは変えない |

### KaizPatchXの差し替え点

クラス名は`jp.ngt.`を省いた。「CrossTie」の列は、同じメソッドをCrossTieが差し替えているか（◯：`@Inject`など、●：`@Overwrite`かASMで中身を置き換え、—：触れていない）。●のメソッドには本MODは書かない。◯でも同じ処理に効く機能は、CrossTieを検出したら止める。

#### 読み込み（機能A）

| 機能 | クラス | メソッド | 中身 | CrossTie |
| --- | --- | --- | --- | --- |
| A2 | `rtm.modelpack.ModelPackLoadThread` | `loadModelFromConfig` | `Model*.json`を集めてスレッドプールで登録する | ◯ |
| A2・A8 | `rtm.modelpack.ModelPackManager` | `registerModelset` | JSONを読んでモデルセットを作る（クライアントではここでモデル・スクリプトまで読む） | — |
| A1・A6 | `rtm.modelpack.ModelPackManager` | `loadModel`・`loadModelDirect`（private） | モデルファイルの共有と読み込み | ◯（`getModelFile`など） |
| A1・A6 | `kaizpatch.fixrtm.model.ModelLoaderKt` | `loadModel` | fixRTMのキャッシュを引き、なければ解析して保存する | ◯ |
| D1 | `ngtlib.renderer.model.MqoModel`・`ObjModel` | コンストラクタ | MQO・OBJのテキスト解析（キャッシュがないときだけ通る） | — |
| A3 | `ngtlib.io.ScriptUtil` | `doScript(String, String)` | Nashornのエンジンを作ってスクリプトを評価する | ● |
| A3 | `rtm.modelpack.ModelPackManager` | `getScript` | スクリプト本文の読み込み（`//include`の展開とキャッシュ） | ◯ |
| A3 | `rtm.render.PartsRenderer` | `getRendererWithScript`（static） | スクリプトを評価し、`renderClass`のレンダラーを作る | — |
| A8 | `rtm.render.ModelObject` | コンストラクタ | モデル・テクスチャ・レンダラーをまとめ、スクリプトの`init()`を呼ぶ | — |

#### 描画（機能B・E・F）

車両は「`RenderVehicleBase.renderVehicleMain` → `ModelObject.renderWithTexture` → 材質ごとに `PartsRenderer.render` → スクリプトの`render()` → 部品ごとに `Parts.render`（表示リストを呼ぶ）」の順に流れる。1両を1フレーム描くたびに、材質の数×描画の段（通常・半透明・発光）だけスクリプトが動く。

| 機能 | クラス | メソッド | 中身 | CrossTie |
| --- | --- | --- | --- | --- |
| B・E2 | `rtm.entity.vehicle.RenderVehicleBase` | `renderVehicleBase`・`renderVehicleMain`（protected） | 車両の位置合わせ、通常・発光・半透明の描き分け、方向幕と光の効果 | ◯（`doRender`）・●（`renderRollsign`） |
| B1・B3 | `rtm.render.ModelObject` | `renderWithTexture` | 材質ごとにテクスチャを結び、レンダラーを呼ぶ | ● |
| B1 | `rtm.render.PartsRenderer` | `render` | スクリプトの`render()`を呼ぶ。マウスで触れる部品があれば、先に選択用の描画（GLのセレクトモード）を毎フレーム行う | ◯ |
| B1・F1 | `rtm.render.Parts` | `render` | 部品を材質ごとの表示リストで描く（初回は表示リストを作る） | ◯ |
| B1 | `rtm.render.BasicVehiclePartsRenderer` | `render`・`renderParts` | スクリプトがない車両の描画 | ● |
| B3 | `rtm.render.PartsRenderer` | `renderLightEffectS`（static） | 光の効果の描画 | ● |
| B1 | `ngtlib.io.ScriptUtil` | `doScriptFunction` | スクリプトの関数呼び出し（毎フレームの`render()`もここを通る） | ● |
| E1 | `rtm.rail.RenderLargeRail` | `renderTileEntityAt` | レールの描画の入口 | ◯ |
| E1・F3 | `rtm.render.RailPartsRenderer` | `renderRail`・`renderStaticParts` | 動かない部分は表示リストに1回だけまとめて描き、以降は呼ぶだけ | ●（`tessellateParts`・`createMatrix`など） |
| E3 | `ngtlib.renderer.GLHelper` | 表示リストとセレクトモードの管理 | | ●（ほぼ全部） |

#### 更新・通信（機能G・H）

| 機能 | クラス | メソッド | 中身 | CrossTie |
| --- | --- | --- | --- | --- |
| G2・H2 | `rtm.entity.train.EntityTrainBase` | `onVehicleUpdate` | 速度の計算、台車の更新、チャンクの確保、ATS | ◯ |
| G2 | `rtm.entity.train.EntityTrainBase` | `updateMovement`（protected） | 先頭車だけが編成全体を動かす | ◯ |
| G1・H3 | `rtm.entity.train.EntityBogie` | `updateBogiePos`・`getRail`（private） | 次の位置のレールを探し、乗り移りを判定する | ◯（`playJointSound`など周辺） |
| G3 | `rtm.entity.train.EntityBogie` | `updateCollision`（private） | 台車ごとに周囲のエンティティを探して連結・衝突を判定する | — |
| H5 | `rtm.entity.train.EntityTrainBase` | `updateChunks`（private） | 編成ごとのチャンクの確保 | ◯（`TrainMinimalChunkLoaderMixin`） |
| G4・H6 | `rtm.entity.vehicle.VehicleTrackerEntry` | `sendLocationToAllClients` | 車両の位置をクライアントへ送る | ◯（間引きあり） |
| D4 | `rtm.rail.util.RailMapBasic`・`RailMapCustom`・`ngtlib.math.BezierCurve` | 位置・向きの計算 | レール上の位置から座標と向きを求める | ◯（`RailMapCustom`）・●（`BezierCurve.getNearlestPoint`） |
| H4 | `rtm.electric.TileEntitySignal`・`TileEntityElectricalWiring`・`rtm.block.tileentity.TileEntityMachineBase` | `updateEntity` | 信号・架線・設置物の毎tickの処理 | ◯（どれも間引きあり） |

### CrossTieと重なる範囲のまとめ

- CrossTieはMixinのクラスが232個（RTM・NGTLib・MCTE・KaizPatchX向けだけで161個）と広く、`@Overwrite`を73か所で使っている。本MODの機能の多くは、CrossTieが入っている環境では止めることになる
- 本番（hakata.nissy.work、WhyFi）はCrossTieを使っていない。本MODはまず「CrossTieなし」の環境での効果を優先し、CrossTieがあるときは重なる機能を止めて共存する
- CrossTieを入れても重ならない見込みの機能：A6〜A8（焼き込みと裏での読み込み）、B2（まとめ描き）、D1〜D3（キャッシュ作成時の処理）、F1・F2（GPUスキニングと行列のまとめ処理。ただし`ModelObject.renderWithTexture`と`Parts.render`を避けて、`RenderVehicleBase`の側から入る必要がある）、G3（同じ編成どうしの当たり判定）、H1（計測）、H2（停車中の編成の休止）
- CrossTieの検出は、Modの一覧（`Loader.isModLoaded("crosstie")`）ではなく、遅延Mixinの段階で読めるクラスの有無（`net.suzumiya.crosstie.CrossTie`など）で行う。Mixin設定を読み込むかどうかを決めるのがMod初期化より前のため

### 段階2へ持ち越すこと

- fixRTMのキャッシュの命中率と、キャッシュあり・なしの起動時間（本番のパック一式で）
- 起動時間の内訳：JSONの登録、モデルの読み込み、スクリプトのコンパイル、スクリプトの`init()`、表示リストの初回作成
- 描画の内訳：スクリプトの`render()`の時間、マウス選択用の描画（セレクトモード）の時間、表示リストの呼び出し回数
- サーバーの内訳：台車の`updateCollision`と`loadChunk`、編成の`updateMovement`、信号・架線の`updateEntity`
