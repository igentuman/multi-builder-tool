package igentuman.mbtool.integration.jei;

import mezz.jei.api.registration.IRecipeTransferRegistration;

final class JeiAe2Compat {
    private JeiAe2Compat() {}

    static void registerTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new MultiblockAE2TransferHandler(), MultiblockStructureCategory.TYPE);
    }
}
