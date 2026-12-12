package igentuman.mbtool.item;

import igentuman.mbtool.Mbtool;
import igentuman.mbtool.registration.MbtoolDataComponents;
import igentuman.mbtool.util.TextUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class StructureRequestItem extends Item {
    public StructureRequestItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(String structureName) {
        ItemStack stack = new ItemStack(Mbtool.STRUCTURE_REQUEST.get());
        if (structureName != null) stack.set(MbtoolDataComponents.REQUEST_STRUCTURE.get(), structureName);
        return stack;
    }

    public static String structure(ItemStack stack) {
        return stack.get(MbtoolDataComponents.REQUEST_STRUCTURE.get());
    }

    public static Component structureName(String key) {
        if (key == null || key.isBlank()) return Component.empty();
        return Component.translatableWithFallback(key, TextUtils.convertToName(key.replace("mbtool.structure.", "")));
    }

    @Override
    public Component getName(ItemStack stack) {
        String structure = structure(stack);
        if (structure != null) {
            return Component.translatable("item.mbtool.structure_request.named", structureName(structure));
        }
        return super.getName(stack);
    }
}
