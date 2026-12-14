package autosell;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AutoSell implements ClientModInitializer {
    private static final int BOTON_VENDER = 53; // ultima casilla del menu (abajo a la derecha)
    private static final int INV_INICIO = 54;   // inventario principal (sin la hotbar)
    private static final int INV_FIN = 80;

    private KeyMapping tecla;
    private boolean activo = false;
    private boolean vendiendo = false;
    private boolean esperandoVenta = false;
    private int espera = 0;
    private int intentos = 0;

    @Override
    public void onInitializeClient() {
        tecla = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("AutoSell Rieles (activar)", InputConstants.KEY_K, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        while (tecla.consumeClick()) {
            activo = !activo;
            reiniciar();
            if (!activo) {
                avisar(mc, "AutoSell desactivado");
            } else if (mc.player != null) {
                int rieles = 0;
                for (int i = 9; i < 36; i++) {
                    ItemStack item = mc.player.getInventory().getItem(i);
                    if (item.is(Items.POWERED_RAIL)) rieles += item.getCount();
                }
                avisar(mc, "AutoSell ACTIVADO - rieles en inventario: " + rieles);
                mc.player.connection.sendCommand("sell"); // abre el menu de una vez
                vendiendo = true;
                espera = 40;
            }
        }
        if (mc.player == null) {
            activo = false;
            return;
        }
        if (!activo || espera-- > 0) return;

        if (mc.gui.screen() instanceof AbstractContainerScreen<?> pantalla
                && pantalla.getTitle().getString().toLowerCase().contains("vender")
                && pantalla.getMenu().slots.size() == 90) {
            usarMenu(mc, pantalla.getMenu());
        } else if (mc.gui.screen() == null && hayRieles(mc)) {
            reiniciar();
            vendiendo = true;
            mc.player.connection.sendCommand("sell");
            espera = 60; // tiempo para que abra el menu
        }
    }

    // Al menos un stack de rieles en el inventario (sin la hotbar)
    private boolean hayRieles(Minecraft mc) {
        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.POWERED_RAIL)) return true;
        }
        return false;
    }

    private void usarMenu(Minecraft mc, AbstractContainerMenu menu) {
        // Si el menu ya esta abierto, espera a que haya rieles
        if (!vendiendo) {
            if (!hayRieles(mc)) return;
            vendiendo = true;
        }

        if (esperandoVenta) {
            if (hayRielesEnMenu(menu)) {
                detener(mc, "AutoSell detenido: el boton no vendio los rieles");
                return;
            }
            reiniciar();
            espera = 20;
            return;
        }

        // Pasa un stack de rieles cada pocos ticks
        for (int i = INV_INICIO; i <= INV_FIN; i++) {
            if (menu.getSlot(i).getItem().is(Items.POWERED_RAIL)) {
                if (++intentos > 60) {
                    detener(mc, "AutoSell detenido: no pude mover los rieles");
                    return;
                }
                click(mc, menu, i, ContainerInput.QUICK_MOVE);
                espera = 3;
                return;
            }
        }

        if (!hayRielesEnMenu(menu)) {
            reiniciar();
            return;
        }

        ItemStack boton = menu.getSlot(BOTON_VENDER).getItem();
        if (boton.isEmpty() || boton.is(Items.POWERED_RAIL)) {
            detener(mc, "AutoSell detenido: no encontre el boton de vender");
            return;
        }
        click(mc, menu, BOTON_VENDER, ContainerInput.PICKUP);
        esperandoVenta = true;
        espera = 20;
    }

    private boolean hayRielesEnMenu(AbstractContainerMenu menu) {
        for (int i = 0; i < INV_INICIO; i++) {
            if (menu.getSlot(i).getItem().is(Items.POWERED_RAIL)) return true;
        }
        return false;
    }

    private void click(Minecraft mc, AbstractContainerMenu menu, int casilla, ContainerInput tipo) {
        mc.gameMode.handleContainerInput(menu.containerId, casilla, 0, tipo, mc.player);
    }

    private void reiniciar() {
        vendiendo = false;
        esperandoVenta = false;
        intentos = 0;
        espera = 0;
    }

    private void detener(Minecraft mc, String motivo) {
        activo = false;
        reiniciar();
        avisar(mc, motivo);
    }

    private void avisar(Minecraft mc, String texto) {
        if (mc.player != null) mc.player.sendOverlayMessage(Component.literal(texto));
    }
}
