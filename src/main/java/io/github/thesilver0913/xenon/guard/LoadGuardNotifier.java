package io.github.thesilver0913.xenon.guard;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** C1（読み込みと描画）・メモリの見張り：ワールドに入っているとき、知らせることがあればチャットに出す（クライアントだけ） */
public final class LoadGuardNotifier {

    private static final int MAX_LISTED = 5;
    private boolean loadFailuresShown;
    private final boolean renderGuard;

    public LoadGuardNotifier(boolean renderGuard) {
        this.renderGuard = renderGuard;
    }

    /** 描画のフレームの終わり：失敗したスクリプトが残したOpenGLのスタックを戻す */
    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && renderGuard) RenderGuard.onFrameEnd();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;

        if (!loadFailuresShown) {
            loadFailuresShown = true;
            List<String> failed = LoadGuard.failures();
            if (!failed.isEmpty()) {
                ChatComponentTranslation head = new ChatComponentTranslation(
                    "projectxenon.load_guard.skipped",
                    failed.size());
                head.getChatStyle()
                    .setColor(EnumChatFormatting.YELLOW);
                mc.thePlayer.addChatMessage(head);
                for (int i = 0; i < Math.min(MAX_LISTED, failed.size()); i++) {
                    mc.thePlayer.addChatMessage(new ChatComponentText(" - " + failed.get(i)));
                }
                if (failed.size() > MAX_LISTED) {
                    mc.thePlayer.addChatMessage(
                        new ChatComponentTranslation("projectxenon.load_guard.more", failed.size() - MAX_LISTED));
                }
            }
        }

        for (String model; (model = RenderGuard.CHAT_QUEUE.poll()) != null;) {
            ChatComponentTranslation msg = new ChatComponentTranslation("projectxenon.render_guard.failed", model);
            msg.getChatStyle()
                .setColor(EnumChatFormatting.YELLOW);
            mc.thePlayer.addChatMessage(msg);
        }

        String memoryWarning = MemoryWatch.takePendingWarning();
        if (memoryWarning != null) {
            ChatComponentTranslation msg = new ChatComponentTranslation("projectxenon.memory.low", memoryWarning);
            msg.getChatStyle()
                .setColor(EnumChatFormatting.RED);
            mc.thePlayer.addChatMessage(msg);
        }
    }
}
