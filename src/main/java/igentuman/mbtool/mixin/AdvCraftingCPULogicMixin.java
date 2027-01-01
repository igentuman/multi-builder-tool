package igentuman.mbtool.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.crafting.execution.CraftingSubmitResult;
import igentuman.mbtool.integration.ae2.CraftingJobTracker;
import igentuman.mbtool.integration.ae2.StructureCraftingManager;
import net.minecraft.server.level.ServerLevel;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU;
import net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AdvCraftingCPULogic.class, remap = false)
public abstract class AdvCraftingCPULogicMixin {
    @Shadow @Final
    private AdvCraftingCPU cpu;

    @Inject(method = "trySubmitJob", at = @At("HEAD"), cancellable = true, remap = false)
    private void mbtool$rejectDuplicate(IGrid grid, ICraftingPlan plan, IActionSource source,
                                        ICraftingRequester requester, CallbackInfoReturnable<ICraftingSubmitResult> callback) {
        if (cpu.getLevel() instanceof ServerLevel level && !StructureCraftingManager.canSubmit(level.getServer(), plan)) {
            callback.setReturnValue(CraftingSubmitResult.INCOMPLETE_PLAN);
        }
    }

    @Inject(method = "trySubmitJob", at = @At("RETURN"), remap = false)
    private void mbtool$recordSubmitted(IGrid grid, ICraftingPlan plan, IActionSource source,
                                        ICraftingRequester requester, CallbackInfoReturnable<ICraftingSubmitResult> callback) {
        if (cpu.getLevel() instanceof ServerLevel level) {
            StructureCraftingManager.recordSubmitted(level.getServer(), plan, callback.getReturnValue(), cpu);
        }
    }

    @Inject(method = "finishJob", at = @At("HEAD"), remap = false)
    private void mbtool$recordFinished(boolean successful, CallbackInfo callback) {
        if (cpu.getLevel() instanceof ServerLevel level) {
            CraftingJobTracker.recordFinished(level.getServer(), cpu, successful);
        }
    }
}
