package io.github.thesilver0913.xenon.config;

/**
 * 設定で個別に切れる機能の一覧。
 * 1つの機能が1つのMixin設定ファイルを持ち、機能を切るとその設定ファイルごと読み込まない（docs/spec.md「差し替え点の選び方」）。
 */
public enum Feature {

    /** 段階0の動作確認用。KaizPatchXの初期化（RTMCore.preInit）でログを1行出すだけ。 */
    PROBE("probe", "mixins.projectxenon.probe.json", true,
        "Stage 0 check: logs one line when KaizPatchX (RTMCore.preInit) initializes. No gameplay effect."),

    /**
     * A3 スクリプトの事前コンパイル。共有のNashornエンジンを1つだけ作り、同じスクリプトは1回だけコンパイルして使い回す。
     * CrossTieが入っているときは、CrossTieが同じ所を置き換えるので読み込まない。
     */
    SCRIPT_CACHE("script_cache", "mixins.projectxenon.script.json", true,
        "A3: compile each RTM script once and reuse it, sharing one script engine (faster pack loading, less memory).\n"
            + "Skipped automatically when CrossTie is installed."),

    /**
     * A9 頂点法線の計算を速くする。モデルの複製（描画スクリプトの init() の前）と、キャッシュがないときの解析で効く。
     * 計算の結果は変わらない。
     */
    FAST_NORMALS("fast_normals", "mixins.projectxenon.normals.json", true,
        "A9: speed up vertex normal calculation of RTM models (used when copying a model for script init\n"
            + "and when parsing a model without cache). The result is the same."),

    /**
     * D1 モデルファイル（MQO・OBJ）の解析で、正規表現と数値の読み取りを速い同じ処理にする。
     * fixRTMのキャッシュがないとき（初回やパックの更新後）だけ通る。
     */
    FAST_PARSE("fast_parse", "mixins.projectxenon.fastparse.json", true,
        "D1: parse MQO/OBJ model files faster (whitespace, V()/UV()/M() fields and numbers) with identical results.\n"
            + "Only used when fixRTM's model cache has no entry (first launch or after a pack update)."),

    /**
     * A9b 描画スクリプトがモデルに触れないとき、init() の前のモデルの複製を省く。
     * settings.verify_skip_init_copy で、省かずに判断が正しいかだけを確かめられる。
     */
    SKIP_INIT_COPY("skip_init_copy", "mixins.projectxenon.copyskip.json", true,
        "A9b: skip copying a model before its render script's init() when the script never touches the model.\n"
            + "Requires fix_model_init_race. See settings.verify_skip_init_copy to check it on your packs."),

    /**
     * C2 複数スレッドでパックを読み込むと、共有モデル（台車など）の部品が空になり表示されなくなる不具合の修正。
     * parallel_load はこの修正が入っているときだけスレッドを増やす。
     */
    FIX_MODEL_INIT_RACE("fix_model_init_race", "mixins.projectxenon.fix_model_init.json", true,
        "C2 fix: with several loading threads, a model shared by several model sets (e.g. bogies) could end up\n"
            + "with no parts and stay invisible. Required by parallel_load."),

    /**
     * A2 並列読み込み。KaizPatchXの既定（loadSpeed=2）では読み込みのスレッド数が「コア数÷3」なので、
     * 4コアでは1本になる。これを「コア数−1」（設定で変えられる）にする。
     */
    PARALLEL_LOAD("parallel_load", "mixins.projectxenon.parallel.json", true,
        "A2: load RTM model packs with more threads (default: CPU cores - 1, see settings.load_threads).\n"
            + "RTM's own default uses cores / 3, which is a single thread on a 4-core CPU."),

    /** 計測用。パックの読み込みの内訳と、ゲーム中のフレーム時間・RTMの描画時間をログに出す。挙動は変えない。 */
    TRANSLUCENT_SKIP("translucent_skip", "mixins.projectxenon.translucent.json", true,
        "B4: in the translucent pass of RTM vehicles, draw only the faces that touch semi-transparent texels.\n"
            + "Faces that touch only opaque texels draw nothing in that pass, so the picture is unchanged.\n"
            + "Turned off while a shader pack is in use. Skipped automatically when CrossTie is installed."),

    LIGHT_SKIP("light_skip", "mixins.projectxenon.lightskip.json", true,
        "B3: in the light pass of RTM vehicles (lamps and lit windows, drawn up to three times), draw only the faces that\n"
            + "touch visible texels of the light texture. Faces over fully transparent texels draw nothing in that pass,\n"
            + "so the picture is unchanged. Turned off while a shader pack is in use. Skipped automatically when CrossTie is installed."),

    SCRIPT_REPLAY("script_replay", "mixins.projectxenon.replay.json", true,
        "B1: for RTM vehicles farther than settings.script_replay_distance, run the render script only every 40 ms\n"
            + "(farther than twice the distance: every 66 ms) and replay the recorded drawing in between.\n"
            + "The vehicle itself still moves smoothly; only animated parts (doors, pantographs, wheels) update less often.\n"
            + "Off while a shader pack is in use."),

    FAST_TEXTURE("fast_texture", "mixins.projectxenon.texture.json", true,
        "B5: load the textures of RTM models with a faster PNG decoder instead of ImageIO and BufferedImage.getRGB.\n"
            + "The pixels are the same. PNG kinds it cannot read (grey, 16-bit, interlaced) use the normal loader.\n"
            + "Off while a shader pack is in use."),

    ASYNC_TEXTURE("async_texture", "mixins.projectxenon.asynctexture.json", true,
        "B5: decode the textures of RTM vehicles and bogies on background threads. A vehicle seen for the first time\n"
            + "appears a few frames later instead of freezing the game while its textures load. Off while a shader pack is in use."),

    VEHICLE_CULLING("vehicle_culling", "mixins.projectxenon.culling.json", true,
        "Skip drawing RTM vehicles and bogies that are completely outside the view (behind or beside the camera).\n"
            + "RTM draws them every frame because it turns off Minecraft's view check for them. The test uses a box around\n"
            + "the whole model, turned the same way as the vehicle (plus the headlight cone only while the lights are on),\n"
            + "so nothing visible is skipped. Off while a shader pack is in use."),

    LOAD_GUARD("load_guard", "mixins.projectxenon.loadguard.json", true,
        "C1: when one model of a pack fails to load (e.g. its script needs a missing mod), skip only that model\n"
            + "instead of stopping the game. Skipped models are listed in the log and once in chat."),

    RENDER_GUARD("render_guard", "mixins.projectxenon.renderguard.json", true,
        "C1: when a model's render script throws an error, pause that model's rendering (10 s, then stop after\n"
            + "3 failures) instead of crashing the game. Reported in the log and once in chat."),

    TICK_GUARD("tick_guard", "mixins.projectxenon.tickguard.json", true,
        "C1: when an RTM entity (train, bogie, installed object...) or block entity (rail, signal, wire...) throws\n"
            + "an error while updating, pause that one object (10 s, then stop after 3 failures) instead of crashing\n"
            + "the server. The object and its save data are kept. Reported in the log and once to online operators."),

    TICK_PROFILE("tick_profile", "mixins.projectxenon.tickprofile.json", true,
        "H1: adds the operator command '/xenon profile [seconds|stop]', which measures how much of each server tick\n"
            + "RTM entities and block entities take, by type, with the slowest place. Costs nothing unless running."),

    /** 画面に描く装置の一覧の removeAll を、消す物がないときは飛ばす（管理者のフォークから移した、クライアントだけ） */
    FAST_TE_LIST("fast_te_list", "mixins.projectxenon.telist.json", true,
        "Skip the scan of the whole tile entity render list when a rebuilt chunk section removed nothing from it.\n"
            + "With thousands of RTM blocks, every chunk section rebuild used to compare against all of them. Client only."),

    /** 信号機のデータを受け取ったとき、区画の作り直しを区画に描かれる部分が変わったときだけにする（フォークから移した、クライアントだけ） */
    SIGNAL_REDRAW("signal_redraw", "mixins.projectxenon.signal.json", true,
        "Signals: rebuild the chunk section only when the part drawn into the chunk (base block, direction, model) changed.\n"
            + "Signal level changes are drawn every frame anyway. Client only."),

    /** ログイン中に届いたRTMのパケットで接続を切られないようにする（フォークから移した、クライアントだけ） */
    LOGIN_PACKET_GUARD("login_packet_guard", "mixins.projectxenon.loginguard.json", true,
        "Ignore RTM packets (sounds, large rails, wires) that arrive while logging in, before the client has a world.\n"
            + "They used to throw NullPointerException and get the connection closed. Client only."),

    /** 車両を描く距離を設定で決める（フォークから移した、クライアントだけ） */
    VEHICLE_RENDER_DISTANCE("vehicle_render_distance", "mixins.projectxenon.renderdist.json", true,
        "Draw trains and other vehicles up to settings.vehicle_render_distance blocks (Minecraft hides them at about 140).\n"
            + "The server only sends vehicles within its view distance and entity tracking range. Client only."),

    /** C2 スクリプトの準備を1回だけにし、古いJava 8ではパックの読み込み中にスクリプトを1本ずつ動かす（フォークから移した） */
    FIX_SCRIPT_INIT("fix_script_init", "mixins.projectxenon.scriptfix.json", true,
        "Fix: prepare RTM's script engine only once when packs load in parallel (a race could break Forge's class loader\n"
            + "and crash with NoClassDefFoundError), and on old Java 8 (such as 1.8.0_51 from the launcher) run scripts one at a\n"
            + "time while packs load, because that Nashorn can freeze when several threads run scripts."),

    /** 編成の車両・台車の所属チャンクのずれを直す（フォークから移した、サーバー） */
    FIX_FORMATION_CHUNK("fix_formation_chunk", "mixins.projectxenon.fix_formation_chunk.json", true,
        "Fix: trains and bogies are moved by the leading car, so their chunk was updated only on their own tick. If the world\n"
            + "was saved in between, the saved chunk did not match the position, and Cauldron-based servers (such as Mohist)\n"
            + "deleted those vehicles on restart. Update the chunk right after the formation moves. Also accept a saved car\n"
            + "index beyond the formation length instead of failing. Server side."),

    /** 読み込みのたびに座席が増える不具合を直す（フォークから移した、サーバー） */
    FIX_SEAT_DUP("fix_seat_dup", "mixins.projectxenon.fix_seat_dup.json", true,
        "Fix: seats are recreated every time a vehicle loads. Old seats loaded late from the save joined the vehicle as well,\n"
            + "so seats at the same place grew with every load. Remove a seat that joins after the seats were recreated.\n"
            + "Server side."),

    /** 編成IDの重なりを直す（フォークから移した、サーバー） */
    FIX_FORMATION_ID("fix_formation_id", "mixins.projectxenon.fix_formation_id.json", true,
        "Fix: a new formation got the current time in milliseconds as its ID, so formations made in the same millisecond\n"
            + "shared an ID and got mixed up after saving. Give each new formation an unused ID. Server side."),

    /** チャンクローダーの強制読み込みを、結果が変わらないときは呼ばない（フォークから移した、サーバー） */
    CHUNK_FORCE_SKIP("chunk_force_skip", "mixins.projectxenon.chunkforce.json", true,
        "Server load: trains and wireless signal converters with the chunk loader on ask Forge to force their chunks every tick,\n"
            + "and Forge rebuilds the forced chunk table of the whole world on every call. Skip the calls when the forced chunks\n"
            + "would stay the same. Server side."),

    /** 大型レールの土台をサーバーのtickの巡回から外す（フォークから移した、サーバー） */
    RAIL_BASE_NO_TICK("rail_base_no_tick", "mixins.projectxenon.railbasetick.json", true,
        "Server load: the blocks of a large rail other than its center have nothing to do on the server each tick, but every\n"
            + "one of them was called. Take them out of the server tick list (the rail centers still tick). Server side."),

    /** スクリプトに無い関数を呼んだときの例外を1回だけ出す（フォークから移した） */
    SCRIPT_MISSING_ONCE("script_missing_once", "mixins.projectxenon.scriptmissing.json", true,
        "When a pack script lacks a function that RTM calls every tick, RTM logged NoSuchMethodException with a stack trace\n"
            + "every time. Log it once per script and function, and skip the call afterwards (it returned nothing anyway)."),

    /** 座席など車両に付いた部品の毎tickの処理を減らす（フォークから移した、サーバー） */
    VEHICLE_PART_TICK("vehicle_part_tick", "mixins.projectxenon.parttick.json", true,
        "Server load: seats and other parts attached to a vehicle skip the position update while the vehicle does not move,\n"
            + "skip Minecraft's water, lava, fire and portal checks (they scanned the blocks in their box every tick), and look\n"
            + "for a missing parent vehicle once a second after the first 2 seconds. Server side."),

    /** 車両の位置パケットを、追跡している人にだけ、変わったときだけ送る（フォークから移した、サーバー） */
    VEHICLE_PACKETS("vehicle_packets", "mixins.projectxenon.vehiclepacket.json", true,
        "Server load and network: send train and bogie position packets only to players tracking the vehicle (instead of\n"
            + "everyone on the server) and only when the position changed (at least every 100 ticks). Check whether players come\n"
            + "into range only after the vehicle moved 4 blocks. Seats attached to a vehicle send no position packets (the client\n"
            + "places them from the vehicle). Server side."),

    /** 同じ編成の車両・台車の位置を同じtickに送る（フォークから移した、サーバー） */
    FORMATION_SEND_ALIGN("formation_send_align", "mixins.projectxenon.sendalign.json", true,
        "Looks: send the positions of all cars and bogies of a formation in the same tick, so coupled cars no longer seem to\n"
            + "dig into each other or drift apart when the server runs below 20 TPS. While the server is slow, send a little\n"
            + "earlier so whole trains do not seem to stop. Server side."),

    /** 何もしない装置（効果のブロック、モデル名の入った電柱）をtickの巡回から外す（フォークから移した、サーバー） */
    TE_NO_TICK("te_no_tick", "mixins.projectxenon.tenotick.json", true,
        "Server load: effect blocks never do anything in their tick, and line poles only fill in a missing model name. Take\n"
            + "them out of the tick list (poles only once they have a model name). Server side."),

    /** 信号機の強さを、毎tickの処理で前と違うときだけ知らせる（フォークから移した、サーバー） */
    SIGNAL_NOTIFY("signal_notify", "mixins.projectxenon.signalnotify.json", true,
        "Server load and network: a signal sent its whole data to everyone watching every time its level was written, and\n"
            + "signal controllers write it twice a tick. Send it once in the signal's tick, only when the level changed. Server side."),

    /** DataMapに同じ値を書き直したときは送り直さない（フォークから移した） */
    DATAMAP_SKIP_SAME("datamap_skip_same", "mixins.projectxenon.datamap.json", true,
        "Network: when a script writes the same value to a synced data map entry again, do not send it again (server), and\n"
            + "do not send a value the server already has, nor the same value more than once a second (client). Only text,\n"
            + "number and true/false entries are compared."),

    /** ログイン時の保護データを、ログインした人にだけ送る（フォークから移した、サーバー） */
    PROTECTION_LOGIN_SELF("protection_login_self", "mixins.projectxenon.protectlogin.json", true,
        "Network: when a player logged in, RTM sent all protection data to every player online (entries times players).\n"
            + "Send it to the player who logged in only. Server side."),

    /** 車両の追跡中のプレイヤーを、まず目印のビットで確かめる（フォークから移した、サーバー） */
    TRACKING_MASK("tracking_mask", "mixins.projectxenon.trackmask.json", true,
        "Server load: for every player that moves, Minecraft asks every vehicle whether the player is in range and tracked.\n"
            + "Answer \"not tracked\" from a 64-bit mask first, without looking up the set. Server side."),

    /** 列車のデータを、列車を見え始めた人にだけ送る（フォークから移した、サーバー） */
    TRAIN_NBT_WATCHER("train_nbt_watcher", "mixins.projectxenon.nbtwatcher.json", true,
        "Network: when a player started to see a train, RTM sent the data of that car to everyone on the server. Send it to\n"
            + "that player only, and again 10 and 40 ticks later (the client drops it when it arrives before the car). Server side."),

    /** チャンクにまたがるレールを置くとき、区間の中心を先に置く（不具合の直し、サーバー） */
    FIX_RAIL_SECTION_ORDER("fix_rail_section_order", "mixins.projectxenon.railorder.json", true,
        "Fix: a large rail crossing chunks is placed as sections, and RTM placed all rail blocks before the section centers.\n"
            + "When a section center was where another section's rail block already was, placing it broke that block and the\n"
            + "whole rail disappeared. Place the section centers first. Server side."),

    /** モデルパックのSHA-1を覚えておく（フォークから移した） */
    PACK_DIGEST_CACHE("pack_digest_cache", "mixins.projectxenon.packdigest.json", true,
        "Startup: RTM read every zip and jar under mods to compute its SHA-1 at every start (most of RTM's construction\n"
            + "time). Reuse the last SHA-1 while the size and modification time of the file stay the same\n"
            + "(fixrtm-cache/xenon-pack-digests.txt; deleting it only makes the next start compute them again)."),

    /** mods以下のファイルの一覧を起動の間使い回す（フォークから移した） */
    FILE_LISTING_CACHE("file_listing_cache", "mixins.projectxenon.filelisting.json", true,
        "Startup: RTM walked through the mods folder and opened every zip and jar each time it looked for a kind of pack\n"
            + "(7 times). Make the list once and reuse it while the folders and archives stay unchanged."),

    /** パックのzipの中のファイルを、名前の表から引く（フォークから移した） */
    ARCHIVE_INDEX("archive_index", "mixins.projectxenon.archiveindex.json", true,
        "Startup: to read one file from a pack zip, RTM went through all entries of the zip. Look it up in a table of\n"
            + "names made once per zip (the same file is chosen)."),

    /** 音のzipの中のファイルを、覚えた並びから引く（フォークから移した、クライアント） */
    SOUND_ZIP_INDEX("sound_zip_index", "mixins.projectxenon.soundindex.json", true,
        "Startup and sounds: to read one sound, RTM opened the sound zip and went through all its entries. Remember the\n"
            + "entries once per zip and the answer for each sound (the same file is chosen). Client only."),

    /** 列車のチャンクローダーで、横のチャンクを確保しない（chunk_force_skip がオンのときだけ働く、サーバー） */
    CHUNK_LOADER_NARROW("chunk_loader_narrow", null, true,
        "Server: the chunk loader of a train asked for all the chunks around each car, but its ticket keeps only as many\n"
            + "chunks as the chunk loader setting, so one chunk beside the car (whichever came last) stayed loaded and was read\n"
            + "on the server thread. Keep the car's own chunk and the chunks it has just passed instead (the same number of\n"
            + "chunks). Works only with chunk_force_skip. Use rail_preload for the chunks ahead. Server side."),

    /** 草と菌糸の更新で、隣の読み込まれていないチャンクを読み込ませない（サーバー） */
    BLOCK_TICK_EDGE("block_tick_edge", "mixins.projectxenon.blocktickedge.json", true,
        "Server: grass and mycelium at the edge of a chunk kept loaded by a chunk loader looked at the chunk beside it when\n"
            + "spreading, which read that chunk from disk on the server thread. Do not load a chunk for that: the grass sees air\n"
            + "there and does not spread (later Minecraft versions skip the same update). Nothing changes where the chunks\n"
            + "around are loaded. Server side."),

    /** チャンクローダーを入れて走る編成の先を、レールに沿って裏で読み込む（サーバー） */
    RAIL_PRELOAD("rail_preload", "mixins.projectxenon.railpreload.json", true,
        "Server: trains with the chunk loader on read the chunks ahead of them on the server thread when they get there.\n"
            + "Follow the rails ahead of each running formation (about 10 seconds ahead) and read those chunks in the\n"
            + "background (Forge's async chunk loading), then keep them loaded until the train has passed. Only the chunks the\n"
            + "rails pass through and the chunks of the rail cores are kept, not the chunks beside the track. Chunks that do not\n"
            + "exist yet are not generated. The tickets are not saved. Server side."),

    /** 追跡し直した座席・列車に乗っている本人へ、乗るパケットを送り直す（振り落とし対策、サーバー） */
    RIDE_RESYNC("ride_resync", "mixins.projectxenon.rideresync.json", true,
        "Riders falling off trains: when the server starts tracking a seat or a train again (it is removed and spawned\n"
            + "again on the client), the rider's own client was never told that it is still riding the new entity, and showed\n"
            + "the rider left behind until sneaking. Send the rider the attach packet again after the spawn. Server side."),

    /** 後ろの台車のレール上の位置探しを、同じ答えのまま速くする（フォークから移した、サーバー） */
    BOGIE_SEARCH("bogie_search", "mixins.projectxenon.bogiesearch.json", true,
        "Server load: each rear bogie looked at every rail point within reach (about 970 points at 80 km/h) to find the one\n"
            + "at the car length from the bogie in front. Skip the points that cannot be closer, using the largest gap between\n"
            + "neighbouring points of each rail (measured once). Always picks the same point as before. A bogie without its\n"
            + "train looks for it once a second after the first 2 seconds. Server side."),

    /** G1：台車の当たり判定で、相手にするもの（台車・車止め・生き物）だけを集める（サーバー） */
    BOGIE_COLLIDE_FILTER("bogie_collide_filter", "mixins.projectxenon.bogiecollide.json", true,
        "Server load: every moving bogie looked for the entities around it each tick and collected all of them (seats,\n"
            + "car bodies...), only to skip all but bogies, bumping posts and living things. Collect only those, in the same\n"
            + "order, so coupling and collisions work exactly as before. Server side."),

    /** G1：車両に付いている台車は、Entityの共通処理（水・溶岩・火・ポータルの判定）をしない（サーバー） */
    BOGIE_LIGHT_TICK("bogie_light_tick", "mixins.projectxenon.bogietick.json", true,
        "Server load: bogies attached to a train skip Minecraft's water, lava, fire and portal checks (they scanned the\n"
            + "blocks in their box every tick), like vehicle_part_tick does for seats. They still remember their previous\n"
            + "position and are removed below the world. A bogie in water or lava no longer splashes or shows flames.\n"
            + "Server side."),

    /** 読み込まれたチャンクの表（LongHashMap）の振り分けを偏らなくする（サーバー・クライアント） */
    CHUNK_HASH_MIX("chunk_hash_mix", "mixins.projectxenon.chunkhash.json", true,
        "Server load: Minecraft keeps loaded chunks in a hash table that sorted them by x XOR z, so every chunk with the\n"
            + "same x XOR z landed in the same bucket. The wider the loaded area (players far apart), the longer the buckets\n"
            + "and the slower every block read and entity update that looks up a chunk. Mix the key before sorting it into a\n"
            + "bucket. The table and every lookup result stay the same. Also used by the client and other Minecraft tables\n"
            + "keyed by chunk position. Server and client side."),

    /** プレイヤーにチャンクを送るたびの、追跡している全エンティティの探しをやめる（サーバー） */
    CHUNK_SEND_LOOKUP("chunk_send_lookup", "mixins.projectxenon.chunksend.json", true,
        "Server load: for every chunk sent to a player, Minecraft went through every tracked entity in the world to find the\n"
            + "ones in that chunk. Take them from the chunk's own list instead. What each player sees stays the same. Server side."),

    /** H2：止まっていて誰も動かしていない編成の毎tickの更新を省く（サーバー） */
    TRAIN_SLEEP("train_sleep", "mixins.projectxenon.trainsleep.json", true,
        "Server load: a parked train still updated every car every tick (speed, bogies, the server script, collisions,\n"
            + "chunk loading, ATS). Some packs' server scripts look through every entity in the world for each car, so this grows\n"
            + "fast with the number of cars. When a formation has stood still for 5 seconds with nobody driving it, no player\n"
            + "within settings.train_sleep_distance, and the same notch, car states (doors, lights, chunk loader...) and\n"
            + "coupling, update its cars only once a second. Any change wakes it at once. Positions, speed and states stay\n"
            + "the same for other mods. Nothing is saved. Server side."),

    /** 大型レールの描き直しの依頼を、見た目が変わるときだけにする（クライアントだけ） */
    RAIL_REDRAW("rail_redraw", "mixins.projectxenon.railredraw.json", true,
        "Large rails ask the client to rebuild their chunk section when the rail center is first found and every time the\n"
            + "rail center receives data. Skip the request when the rail block would look the same as when the section was\n"
            + "last built (same ballast block, height and corner heights), and for air blocks. Reduces FPS drops while chunks\n"
            + "with many rails load. Client only."),

    /** ForgeMultipartがデータを受け取ったときの無駄な明るさの計算を省く（クライアントだけ、ForgeMultipartがあるときだけ当たる） */
    MULTIPART_LIGHT("multipart_light", "mixins.projectxenon.multipartlight.json", true,
        "ForgeMultipart (used by ProjectRed and others): when the client receives a multipart tile's data, it puts the same\n"
            + "block again, which does nothing but forces a light recalculation before the parts are loaded. Light-emitting\n"
            + "parts are treated as dark, so the light around them is erased and recalculated, which can freeze the game for\n"
            + "tens of seconds right after joining a server with many lights. Skip putting the same block again on the client.\n"
            + "The light stays as the server sent it. Client only. Does nothing without ForgeMultipart."),

    /** 高速で走る編成の連結面のめり込みを抑える（クライアントだけ） */
    TRAIN_SMOOTH("train_smooth", "mixins.projectxenon.trainsmooth.json", true,
        "Coupled cars clipped into each other or drifted apart at high speed. Two causes: a car jumped to the position stored in\n"
            + "its data whenever the data was sent again (each time someone starts to see it), and each car moved to its last\n"
            + "received position on its own, so cars whose packets came at different ticks were drawn at different times.\n"
            + "Keep the position of a moving train when its data arrives, and start all cars of a formation in the same tick\n"
            + "toward positions of the same time (waits up to 2 ticks). Trains only, not cars or planes. Client only."),

    /** 列車からの振り落としを調べるため、乗っている状態がおかしくなった瞬間をログに出す（クライアントだけ、測るだけ） */
    RIDE_WATCH("ride_watch", "mixins.projectxenon.ridewatch.json", true,
        "Investigation: while riding an RTM seat, floor or vehicle, log the moment something goes wrong (the seat has no train\n"
            + "on the client, the player drifts away from the seat, the moving train stops being updated or stops receiving\n"
            + "position packets, or the ride ends without sneaking), with positions and recent packets. Prefix [ride_watch].\n"
            + "Client only. No gameplay effect."),

    MEMORY_GUARD("memory_guard", null, true,
        "Watch the Java heap. When it stays above settings.memory_warn_percent after garbage collection,\n"
            + "log the numbers and warn once in chat (at most every 10 minutes). No gameplay effect."),

    PROFILE("profile", "mixins.projectxenon.profile.json", false,
        "Measurement: logs RTM model pack loading time and, in game, frame time, RTM render time and chunk updates\n"
            + "(how many sections were rebuilt and which blocks and code asked for it) every 10 s (prefix [profile]). No gameplay effect.");

    /** cfgファイルでの項目名 */
    public final String key;
    /** この機能のMixin設定ファイル（src/main/resources直下） */
    /** Mixinを使わない機能は null */
    public final String mixinConfig;
    public final boolean defaultEnabled;
    /** cfgファイルに書く説明。cfgは利用者が開くので英語にする */
    public final String comment;

    Feature(String key, String mixinConfig, boolean defaultEnabled, String comment) {
        this.key = key;
        this.mixinConfig = mixinConfig;
        this.defaultEnabled = defaultEnabled;
        this.comment = comment;
    }

    /** Mixin設定ファイル名から機能を引く。見つからなければnull。 */
    public static Feature byMixinConfig(String mixinConfig) {
        for (Feature feature : values()) {
            if (feature.mixinConfig != null && feature.mixinConfig.equals(mixinConfig)) return feature;
        }
        return null;
    }
}
