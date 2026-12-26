package de.craftertweaks.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow @Final protected AbstractContainerMenu menu;

    @Shadow
    protected abstract void slotClicked(Slot slot, int slotId, int button, ClickType type);

    @Unique private static final int NONE = 0, DISABLE = 1, ENABLE = 2, MOVE = 3;
    @Unique private int ct$mode = NONE;
    @Unique private double ct$lastX, ct$lastY;
    @Unique private Slot ct$lastSlot;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ct$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        ct$mode = NONE;
        ct$lastSlot = null;
        if (!((Object) this instanceof CrafterScreen)) return;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !menu.getCarried().isEmpty()) return;

        Slot slot = ct$slotAt(event.x(), event.y());
        if (slot == null) return;

        if (event.hasShiftDown() && slot.hasItem()) {
            ct$mode = MOVE;
        } else if (slot instanceof CrafterSlot && !slot.hasItem()) {
            // Der erste Slot bestimmt, ob beim Ziehen gesperrt oder entsperrt wird
            ct$mode = ((CrafterMenu) menu).isSlotDisabled(slot.index) ? ENABLE : DISABLE;
        } else {
            return;
        }

        ct$lastX = event.x();
        ct$lastY = event.y();
        ct$apply(slot);
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void ct$drag(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (ct$mode == NONE) return;

        // Zwischenpunkte prüfen, damit schnelle Bewegungen keinen Slot überspringen
        int steps = Math.max(1, (int) (Math.hypot(event.x() - ct$lastX, event.y() - ct$lastY) / 4));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Slot slot = ct$slotAt(ct$lastX + (event.x() - ct$lastX) * t,
                                  ct$lastY + (event.y() - ct$lastY) * t);
            if (slot != null) ct$apply(slot);
            else ct$lastSlot = null;
        }
        ct$lastX = event.x();
        ct$lastY = event.y();
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void ct$release(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ct$mode == NONE) return;
        ct$mode = NONE;
        ct$lastSlot = null;
        cir.setReturnValue(true);
    }

    @Unique
    private void ct$apply(Slot slot) {
        if (slot == ct$lastSlot) return;
        ct$lastSlot = slot;

        if (ct$mode == MOVE) {
            if (slot.hasItem()) slotClicked(slot, slot.index, 0, ClickType.QUICK_MOVE);
        } else if (slot instanceof CrafterSlot && !slot.hasItem()) {
            boolean disabled = ((CrafterMenu) menu).isSlotDisabled(slot.index);
            if (disabled == (ct$mode == ENABLE)) {
                slotClicked(slot, slot.index, 0, ClickType.PICKUP);
            }
        }
    }

    @Unique
    private Slot ct$slotAt(double x, double y) {
        for (Slot slot : menu.slots) {
            double sx = x - leftPos - slot.x;
            double sy = y - topPos - slot.y;
            if (slot.isActive() && sx >= -1 && sx < 17 && sy >= -1 && sy < 17) return slot;
        }
        return null;
    }
}
