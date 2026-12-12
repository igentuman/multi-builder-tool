package igentuman.mbtool.mixin;

import igentuman.mbtool.util.ModUtil;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class MBToolMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
        // Called when the mixin config is loaded
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".CraftingCPUClusterMixin")
                || mixinClassName.endsWith(".CraftingCpuLogicMixin")) {
            return isModPresent("ae2");
        }
        if (mixinClassName.contains(".ftbquests.")) {
            return isModPresent("ftbquests") && isModPresent("ftblibrary");
        }
        // Check if JEMM is loaded before applying MultiblockWidgetMixin
        /*if (mixinClassName.equals("igentuman.mbtool.mixin.MultiblockWidgetMixin")) {
            return ModUtil.isJEMMLoaded();
        }*/
        
        // Apply all other mixins by default
        return true;
    }

    private static boolean isModPresent(String modId) {
        LoadingModList mods = LoadingModList.get();
        return mods != null && mods.getModFileById(modId) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        // Called to accept target classes
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // Called before mixin is applied
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // Called after mixin is applied
    }
}