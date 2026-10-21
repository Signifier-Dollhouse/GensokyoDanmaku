package vibe.liteming.gensokyodanmaku.compat.curios;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.ISpellItem;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Predicate;

/** YH's optional Curios spell lookup, using the 1.21 Optional-based API. */
public final class CuriosSpellCards {
	private CuriosSpellCards() {}

	public static ItemStack findFirstSpellItem(LivingEntity player, Predicate<ItemStack> predicate) {
		if (!ModList.get().isLoaded("curios")) return ItemStack.EMPTY;
		Access access = LazyAccess.INSTANCE;
		if (access == null) return ItemStack.EMPTY;
		try {
			var inventory = (Optional<?>) access.inventory().invoke(null, player);
			if (inventory.isEmpty()) return ItemStack.EMPTY;
			Predicate<ItemStack> spell = stack -> stack.getItem() instanceof ISpellItem item
					&& item.isCastReady(stack) && predicate.test(stack);
			var result = (Optional<?>) access.findFirst().invoke(inventory.get(), spell);
			return result.isPresent() ? (ItemStack) access.stack().invoke(result.get()) : ItemStack.EMPTY;
		} catch (ReflectiveOperationException | LinkageError ignored) {
			return ItemStack.EMPTY;
		}
	}

	private static final class LazyAccess {
		private static final Access INSTANCE = Access.load();
	}

	private record Access(Method inventory, Method findFirst, Method stack) {
		private static Access load() {
			try {
				Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
				Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
				Class<?> result = Class.forName("top.theillusivec4.curios.api.SlotResult");
				return new Access(api.getMethod("getCuriosInventory", LivingEntity.class),
						handler.getMethod("findFirstCurio", Predicate.class), result.getMethod("stack"));
			} catch (ReflectiveOperationException | LinkageError ignored) {
				return null;
			}
		}
	}
}
