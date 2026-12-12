package igentuman.mbtool.integration.emi;

import appeng.menu.me.items.PatternEncodingTermMenu;
import dev.emi.emi.api.EmiRegistry;
import igentuman.mbtool.integration.ae2.MbtoolRecipeHandler;

final class EmiAe2Compat {
    private EmiAe2Compat() {}

    static void register(EmiRegistry registry) {
        registry.addRecipeHandler(PatternEncodingTermMenu.TYPE, new MbtoolRecipeHandler<>());
    }
}
