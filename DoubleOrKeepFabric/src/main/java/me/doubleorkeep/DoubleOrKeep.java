package me.doubleorkeep;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

public class DoubleOrKeep implements ClientModInitializer {
    // GUESSED payment messages. Change these to match what BagelSMP actually shows.
    // Both are anchored to the start and end so normal player chat can't fake them.
    private static final String NAME = "(?<name>\\.?\\w{1,16})";
    private static final String AMOUNT = "\\$?(?<amount>[\\d,]+(?:\\.\\d+)?[kKmMbB]?)";
    private static final Pattern[] PAYMENTS = {
        Pattern.compile("^" + NAME + " (?:has )?(?:paid|sent) you " + AMOUNT + "[.!]?$"),
        Pattern.compile("^You (?:have )?received " + AMOUNT + " from " + NAME + "[.!]?$"),
    };

    private final Queue<Component> pending = new ArrayDeque<>();

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) check(message.getString().replaceAll("§.", "").trim());
        });
        // Show the buttons a tick later, so they appear under the payment message.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (client.player != null && !pending.isEmpty()) {
                client.player.sendSystemMessage(pending.poll());
            }
        });
    }

    private void check(String text) {
        var server = Minecraft.getInstance().getCurrentServer();
        if (server == null || !server.ip.toLowerCase(Locale.ROOT).contains("bagelsmp")) return;

        for (Pattern pattern : PAYMENTS) {
            Matcher m = pattern.matcher(text);
            if (!m.matches()) continue;
            String name = m.group("name");
            String twice = doubled(m.group("amount"));
            if (twice != null) pending.add(buttons(name, twice));
            return;
        }
    }

    private static String doubled(String amount) {
        String s = amount.replace(",", "").toLowerCase(Locale.ROOT);
        int zeros = s.endsWith("k") ? 3 : s.endsWith("m") ? 6 : s.endsWith("b") ? 9 : 0;
        if (zeros > 0) s = s.substring(0, s.length() - 1);
        try {
            return new BigDecimal(s).movePointRight(zeros).multiply(BigDecimal.valueOf(2))
                    .stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // PAY only fills in the chat box. You press Enter to actually send the money.
    private static Component buttons(String name, String amount) {
        return Component.literal("[PAY 2x: " + amount + "]")
                .withStyle(s -> s.withColor(0x55FF55)
                        .withClickEvent(new ClickEvent.SuggestCommand("/pay " + name + " " + amount)))
                .append(Component.literal("  "))
                .append(Component.literal("[DON'T PAY]")
                        .withStyle(s -> s.withColor(0xFF5555)
                                .withClickEvent(new ClickEvent.SuggestCommand(""))));
    }
}
