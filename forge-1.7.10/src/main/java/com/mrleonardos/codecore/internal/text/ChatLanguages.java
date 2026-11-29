package com.mrleonardos.codecore.internal.text;

import java.lang.reflect.Field;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.IChatComponent;

import com.mrleonardos.codecore.platform.ServerTexts;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.ChannelPromise;

public final class ChatLanguages {

    static final String HANDLER = "codecore:texts";
    private static final String VANILLA_HANDLER = "packet_handler";
    private static final Field CHANNEL = ReflectionHelper.findField(NetworkManager.class, "channel", "field_150746_k");
    private static final Field COMPONENT = ReflectionHelper.findField(S02PacketChat.class, "field_148919_a");
    private static final Field CHAT = ReflectionHelper.findField(S02PacketChat.class, "field_148918_b");

    @SubscribeEvent
    public void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            attach((EntityPlayerMP) event.player);
        }
    }

    static void attach(EntityPlayerMP player) {
        Channel channel;
        try {
            channel = (Channel) CHANNEL.get(player.playerNetServerHandler.netManager);
        } catch (IllegalAccessException unreachable) {
            return;
        }
        if (channel == null) {
            return;
        }
        ChannelPipeline pipeline = channel.pipeline();
        if (pipeline.get(HANDLER) != null) {
            return;
        }
        if (pipeline.get(VANILLA_HANDLER) != null) {
            pipeline.addBefore(VANILLA_HANDLER, HANDLER, new Translator(player));
        } else {
            pipeline.addLast(HANDLER, new Translator(player));
        }
    }

    static boolean mentions(IChatComponent component) {
        if (component instanceof LocalizedLine) {
            return true;
        }
        for (Object sibling : component.getSiblings()) {
            if (mentions((IChatComponent) sibling)) {
                return true;
            }
        }
        return false;
    }

    static IChatComponent localize(IChatComponent component, String language) {
        IChatComponent base = component instanceof LocalizedLine ? ((LocalizedLine) component).in(language)
            : component.createCopy();
        base.getSiblings()
            .clear();
        for (Object sibling : component.getSiblings()) {
            base.appendSibling(localize((IChatComponent) sibling, language));
        }
        return base;
    }

    private static final class Translator extends ChannelOutboundHandlerAdapter {

        private final EntityPlayerMP player;

        private Translator(EntityPlayerMP player) {
            this.player = player;
        }

        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
            Object outgoing = message;
            if (message instanceof S02PacketChat) {
                IChatComponent component = (IChatComponent) COMPONENT.get(message);
                if (component != null && mentions(component)) {
                    outgoing = new S02PacketChat(
                        localize(component, ServerTexts.languageOf(player)),
                        CHAT.getBoolean(message));
                }
            }
            super.write(context, outgoing, promise);
        }
    }
}
