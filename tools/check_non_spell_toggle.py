"""Run production non-spell stop paths with Java adapters; no game/render test."""
from pathlib import Path
import subprocess
import tempfile
import sys

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    item = (ROOT / "content/item/danmaku/DynamicSpellItem.java").read_text(encoding="utf-8")
    helper = (ROOT / "content/capability/GrazeHelper.java").read_text(encoding="utf-8")
    container = (ROOT / "content/spell/item/SpellContainer.java").read_text(encoding="utf-8")
    controls = (ROOT / "compat/stg/control/ClassicControlService.java").read_text(encoding="utf-8")
    proxy = (ROOT / "content/entity/danmaku/DanmakuProxyEntity.java").read_text(encoding="utf-8")
    halt = method(proxy, "public void stopGenerationPreserveDanmaku()")
    toggle = method(item, "if (player instanceof ServerPlayer sp0 && nonSpell)")
    start = item.index("if (!tryStartProxy(")
    commit = item[item.index("if (nonSpell && GrazeCapability", start):item.index("// certified cards", start)]
    assert "return false;" in item[start:item.index(commit)]
    stop = method(container, "public static void clearActiveNonSpell(ServerPlayer sp)")
    editor = method(helper, "public static void closeActiveNonSpellForEditor(ServerPlayer player)")
    keyup = method(controls, "if (action == ClassicControlRequestToServer.NON_SPELL_OFF)")
    java = r'''
import java.util.*;
class Player {}
class ServerPlayer extends Player {
 final GrazeCapability cap=new GrazeCapability(); boolean beaten;
 final SpellContainer data=new SpellContainer();
 boolean hasEffect(Object effect){return beaten;}
}
class GrazeCapability {
 String key; static final Holder HOLDER=new Holder();
 static class Holder {GrazeCapability get(ServerPlayer p){return p.cap;}}
 boolean isNonSpellActive(String other){return Objects.equals(key,other);}
 String getActiveNonSpellCardKey(){return key;}
 void setActiveNonSpellCard(String card){key=card;}
 void activateLastSpell(){}
 void clearActiveNonSpellCard(){key=null;}
}
class GrazeHelper {
 static void onPlayerSpellCast(ServerPlayer p){}
 static String spellCardKey(String stack){return stack;}
 EDITOR
}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect {Object holder(){return this;}}}
enum SpellCardType {NON_SPELL,SPELL}
class DanmakuProxyEntity {
 final SpellCardType type; boolean generationStopped,removed,ending; int bullets=4;
 DanmakuProxyEntity(SpellCardType type){this.type=type;}
 boolean isRemoved(){return removed;} SpellCardType cardType(){return type;}
 HALT
 void tick(){if(!generationStopped && !removed)bullets++;}
}
class L2LibReg {static final Reg CONDITIONAL=new Reg();static class Reg {
 Reg type(){return this;} Data getOrCreate(ServerPlayer p){return new Data(p);}
 } record Data(ServerPlayer p) {
 SpellContainer getOrCreateData(Object key,java.util.function.Supplier<SpellContainer> factory){return p.data;}
 }}
class SpellContainer {
 static void trackProxy(ServerPlayer p,DanmakuProxyEntity proxy,String key){p.data.proxies.add(proxy);}
 static final Object SPELL=new Object(); final List<DanmakuProxyEntity> proxies=new ArrayList<>();
 STOP
}
class ClassicControlRequestToServer {static final int NON_SPELL_OFF=4;}
class DynamicSpellItem {
 static void replace(ServerPlayer sp,String cardKey,DanmakuProxyEntity proxy){
  boolean nonSpell=true,lastSpell=false;COMMIT
 }
 static boolean toggle(String stack,Player player,boolean nonSpell){TOGGLE return false;}
}
class ClassicControlService {static void input(ServerPlayer player,int action){KEYUP}}
public class CheckNonSpellToggle {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static DanmakuProxyEntity non(ServerPlayer p,String key){
  var proxy=new DanmakuProxyEntity(SpellCardType.NON_SPELL);p.data.proxies.add(proxy);p.cap.key=key;return proxy;
 }
 public static void main(String[] args){
  var p=new ServerPlayer();var a=non(p,"a");
  var spell=new DanmakuProxyEntity(SpellCardType.SPELL);p.data.proxies.add(spell);
  check(DynamicSpellItem.toggle("a",p,true),"same-card toggle did not finish as disable");
  check(a.generationStopped && p.cap.key==null,"same-card disable only cleared marker");
  a.tick();spell.tick();
  check(a.bullets==4 && !a.removed,"disable erased existing bullets or kept firing");
  check(spell.bullets==5 && !spell.generationStopped,"disable stopped independent spell card");
  var b=non(p,"b");
  check(!DynamicSpellItem.toggle("c",p,true),"switch did not proceed to new cast");
  check(!b.generationStopped && "b".equals(p.cap.key),"switch stopped old card before successful spawn");
  var c=new DanmakuProxyEntity(SpellCardType.NON_SPELL);
  DynamicSpellItem.replace(p,"c",c);b.tick();c.tick();
  check(b.generationStopped && !b.removed && b.bullets==4,"switch erased bullets or kept firing");
  check("c".equals(p.cap.key) && p.data.proxies.contains(c) && c.bullets==5,"new card not active");
  GrazeHelper.closeActiveNonSpellForEditor(p);
  check(c.generationStopped && p.cap.key==null && !spell.generationStopped,"editor failed to stop only non-spell");
  var d=non(p,"d");ClassicControlService.input(p,ClassicControlRequestToServer.NON_SPELL_OFF);
  check(d.generationStopped && p.cap.key==null && !spell.generationStopped,"key release interrupted spell or kept firing");
  var other=new ServerPlayer();var e=non(other,"other");
  GrazeHelper.closeActiveNonSpellForEditor(p);
  check(!e.generationStopped && other.cap.key.equals("other"),"stop leaked to another player");
  System.out.println("PASS: same-card off, replacement, editor close, key release, spell isolation, existing-bullet preservation and player isolation");
 }
}
'''.replace("COMMIT", commit).replace("TOGGLE", toggle).replace("EDITOR", editor).replace("STOP", stop).replace("KEYUP", keyup).replace("HALT", halt)
    with tempfile.TemporaryDirectory(prefix="gd-non-spell-") as directory:
        source = Path(directory) / "CheckNonSpellToggle.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(source)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckNonSpellToggle"], check=True)


if __name__ == "__main__":
    main()
