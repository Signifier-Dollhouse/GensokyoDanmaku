"""Compile the real optional bridge with narrow API adapters, not a game runtime."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
BRIDGE = "vibe/liteming/gensokyodanmaku/compat/curios/CuriosSpellCards.java"


def main():
    files = {
        "net/minecraft/world/entity/LivingEntity.java": "package net.minecraft.world.entity; public class LivingEntity {}",
        "net/minecraft/world/item/ItemStack.java": """package net.minecraft.world.item;
public class ItemStack {public static final ItemStack EMPTY=new ItemStack(null);final Object item;
public ItemStack(Object item){this.item=item;}public Object getItem(){return item;}}""",
        "net/neoforged/fml/ModList.java": """package net.neoforged.fml;
public class ModList {public static boolean loaded;public static ModList get(){return new ModList();}
public boolean isLoaded(String id){return loaded;}}""",
        "vibe/liteming/gensokyodanmaku/content/item/danmaku/ISpellItem.java": """package vibe.liteming.gensokyodanmaku.content.item.danmaku;
import net.minecraft.world.item.ItemStack;public interface ISpellItem {boolean isCastReady(ItemStack stack);}""",
        "Check.java": """import net.minecraft.world.entity.LivingEntity;import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;import vibe.liteming.gensokyodanmaku.compat.curios.CuriosSpellCards;
public class Check {public static void main(String[] args){var player=new LivingEntity();
if(CuriosSpellCards.findFirstSpellItem(player,s->true)!=ItemStack.EMPTY)throw new AssertionError("disabled");
ModList.loaded=true;
if(CuriosSpellCards.findFirstSpellItem(player,s->true)!=ItemStack.EMPTY)throw new AssertionError("missing");}}""",
    }
    curios = {
        "top/theillusivec4/curios/api/type/capability/ICuriosItemHandler.java": """package top.theillusivec4.curios.api.type.capability;
import java.util.*;import java.util.function.Predicate;import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotResult;
public interface ICuriosItemHandler {Optional<SlotResult> findFirstCurio(Predicate<ItemStack> predicate);}""",
        "top/theillusivec4/curios/api/SlotResult.java": """package top.theillusivec4.curios.api;
import net.minecraft.world.item.ItemStack;public record SlotResult(ItemStack stack) {}""",
        "top/theillusivec4/curios/api/CuriosApi.java": """package top.theillusivec4.curios.api;
import java.util.*;import net.minecraft.world.entity.LivingEntity;import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
public class CuriosApi {public static List<ItemStack> stacks=new ArrayList<>();public static boolean absent;
public static Optional<ICuriosItemHandler> getCuriosInventory(LivingEntity player){
return absent?Optional.empty():Optional.of(p->stacks.stream().filter(p).findFirst().map(SlotResult::new));}}""",
    }
    with tempfile.TemporaryDirectory() as folder:
        base = Path(folder)
        files[BRIDGE] = (ROOT / "src/main/java" / BRIDGE).read_text(encoding="utf-8")
        for name, body in files.items():
            path = base / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body, encoding="utf-8")
        def run():
            subprocess.run(["javac", "-d", str(base / "classes"), *map(str, base.rglob("*.java"))], check=True)
            subprocess.run(["java", "-cp", str(base / "classes"), "Check"], check=True)
        run()  # No Curios classes on the classpath, even with loaded=true.
        for name, body in curios.items():
            path = base / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body, encoding="utf-8")
        (base / "Check.java").write_text("""import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;import net.neoforged.fml.ModList;
import vibe.liteming.gensokyodanmaku.compat.curios.CuriosSpellCards;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.ISpellItem;
import top.theillusivec4.curios.api.CuriosApi;
public class Check {public static void main(String[] args){ModList.loaded=true;var p=new LivingEntity();
CuriosApi.absent=true;if(CuriosSpellCards.findFirstSpellItem(p,s->true)!=ItemStack.EMPTY)throw new AssertionError();
CuriosApi.absent=false;var broken=new ItemStack((ISpellItem)s->false);
var excluded=new ItemStack((ISpellItem)s->true);var valid=new ItemStack((ISpellItem)s->true);
CuriosApi.stacks.add(new ItemStack(new Object()));CuriosApi.stacks.add(broken);
CuriosApi.stacks.add(excluded);CuriosApi.stacks.add(valid);
if(CuriosSpellCards.findFirstSpellItem(p,s->s!=excluded)!=valid)throw new AssertionError("selection");
if(CuriosSpellCards.findFirstSpellItem(p,s->false)!=ItemStack.EMPTY)throw new AssertionError("predicate");}}
""", encoding="utf-8")
        run()
    print("PASS: real Curios bridge with absent API, absent inventory, readiness and caller predicate")


if __name__ == "__main__":
    main()
