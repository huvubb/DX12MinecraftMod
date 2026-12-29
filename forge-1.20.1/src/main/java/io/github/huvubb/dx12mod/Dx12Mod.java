package io.github.huvubb.dx12mod;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Dx12Mod.MOD_ID)
public final class Dx12Mod {
    public static final String MOD_ID = "dx12mod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public Dx12Mod() {
        ModLoadingContext.get().registerExtensionPoint(
                IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(
                        () -> NetworkConstants.IGNORESERVERONLY,
                        (remoteVersion, isServer) -> true));

        if (FMLEnvironment.dist == Dist.CLIENT) {
            LOGGER.info("[DX12] {}. Press F3 after the window opens to see the verified backend.", Dx12Bootstrap.getStatusLine());
        }
    }
}
