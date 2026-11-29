package dev.gravador;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Notificação com a mesma aparência das conquistas. */
final class RecorderToast implements Toast {
    private static final Identifier TEXTURE = Identifier.ofVanilla("toast/advancement");

    private final Text title;
    private final Text detail;

    private RecorderToast(Text title, Text detail) {
        this.title = title;
        this.detail = detail;
    }

    static void show(String titleKey, String detailKey) {
        MinecraftClient.getInstance().getToastManager().add(new RecorderToast(
                Text.translatable(titleKey), detailKey == null ? null : Text.translatable(detailKey)));
    }

    @Override
    public Visibility draw(DrawContext context, ToastManager manager, long startTime) {
        context.drawGuiTexture(TEXTURE, 0, 0, getWidth(), getHeight());
        var font = manager.getClient().textRenderer;
        context.drawText(font, title, 30, detail == null ? 12 : 7, 0xFFFFFF00, false);
        if (detail != null) context.drawText(font, detail, 30, 18, 0xFFFFFFFF, false);
        context.drawItemWithoutEntity(new ItemStack(Items.SPYGLASS), 8, 8);
        return startTime >= 5000.0 * manager.getNotificationDisplayTimeMultiplier()
                ? Visibility.HIDE : Visibility.SHOW;
    }
}
