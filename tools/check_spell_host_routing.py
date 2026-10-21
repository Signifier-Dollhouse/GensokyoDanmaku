"""Execute production reapply/stop routing with small world and runtime adapters.

No Minecraft startup: this checks native-host/driver routing and cleanup, not
actual projectile motion, NeoForge events, or packet transport.
"""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def method(source, signature):
    start = source.index(signature)
    opening = source.index('{', start)
    depth = 1
    end = opening + 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


def main():
    source = (ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/runtime/SpellRuntimeAccess.java').read_text('utf-8')
    methods = '\n'.join(method(source, signature) for signature in (
        'public static int reapply(MinecraftServer server, ResourceLocation spellId, boolean clearScreen)',
        'public static int stop(MinecraftServer server, ResourceLocation spellId, boolean eraseProjectiles)',
        'private static SpellRuntimeHost runtimeHost(Entity entity)',
    )).replace('vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints', 'YsmSpellHints')
    host = (ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/runtime/SpellRuntimeHost.java').read_text('utf-8')
    stop_host = method(host, 'default void stopSpellRuntime(boolean eraseProjectiles)').replace(
        'vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints', 'YsmSpellHints')
    java = r'''
import java.util.*;
record ResourceLocation(String value) {}
record SpellDefinition(ResourceLocation id) {}
class Entity {}
class LivingEntity extends Entity {}
class MinecraftServer {
 final List<Level> levels = new ArrayList<>();
 List<Level> getAllLevels(){return levels;}
}
record Level(List<Entity> entities) {List<Entity> getAllEntities(){return entities;}}
interface SpellRuntimeHost {
 STOP_HOST
 boolean hasSpell(ResourceLocation id);
 void switchSpellDefinition(SpellDefinition def,boolean clear);
 void eraseDanmaku(Object player);
 Object getSpellRuntime();
 void clearTemporarySpellCircle();
 void setSpellRuntime(Object runtime);
 void syncSpellState();
}
class Host extends LivingEntity implements SpellRuntimeHost {
 SpellDefinition runtime; int switches,erases,circles,syncs; boolean clearRequested;
 Host(SpellDefinition d){runtime=d;}
 public boolean hasSpell(ResourceLocation id){return runtime!=null && runtime.id().equals(id);}
 public void switchSpellDefinition(SpellDefinition d,boolean clear){runtime=d;switches++;clearRequested=clear;}
 public void eraseDanmaku(Object p){erases++;}
 public Object getSpellRuntime(){return runtime;}
 public void clearTemporarySpellCircle(){circles++;}
 public void setSpellRuntime(Object r){runtime=(SpellDefinition)r;}
 public void syncSpellState(){syncs++;}
}
class MobSpellDriver extends Host {
 final LivingEntity host; boolean stopped,eraseRequested;
 MobSpellDriver(LivingEntity host,SpellDefinition d){super(d);this.host=host;}
 LivingEntity getHost(){return host;}
}
class MobSpellManager {
 static final Map<LivingEntity,MobSpellDriver> drivers=new IdentityHashMap<>();
 static MobSpellDriver getDriver(LivingEntity host){return drivers.get(host);}
 static void stopSpell(LivingEntity host,boolean erase){
  var driver=drivers.get(host);driver.stopped=true;driver.eraseRequested=erase;driver.runtime=null;
  if(erase)drivers.remove(host);
 }
}
class SpellRegistry {
 static final Map<ResourceLocation,SpellDefinition> definitions=new HashMap<>();
 static SpellDefinition get(ResourceLocation id){return definitions.get(id);}
}
class YsmSpellHints {static int clears;static void clearRuntime(Object runtime){clears++;}}
class Access { METHODS }
public class Check {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  var id=new ResourceLocation("test:boss");var other=new ResourceLocation("test:other");
  var old=new SpellDefinition(id);var next=new SpellDefinition(id);SpellRegistry.definitions.put(id,next);
  var nativeHost=new Host(old);var mob=new LivingEntity();var driver=new MobSpellDriver(mob,old);
  var ignored=new Host(new SpellDefinition(other));MobSpellManager.drivers.put(mob,driver);
  var server=new MinecraftServer();server.levels.add(new Level(List.of(nativeHost,new Entity())));
  server.levels.add(new Level(List.of(mob,ignored,new LivingEntity())));
  check(Access.reapply(server,id,false)==2,"reapply missed a host across dimensions");
  check(nativeHost.runtime==next && driver.runtime==next,"registry edit did not reach both host kinds");
  check(nativeHost.switches==1 && driver.switches==1 && ignored.switches==0,"duplicate or unrelated reapply");
  check(!nativeHost.clearRequested && !driver.clearRequested,"clearScreen=false was lost");
  check(Access.reapply(server,id,true)==2 && driver.clearRequested && nativeHost.clearRequested,"clearScreen=true was lost");
  check(Access.stop(server,id,false)==2,"stop missed driver");
  check(driver.stopped && !driver.eraseRequested && MobSpellManager.getDriver(mob)==driver,"draining stop bypassed manager");
  check(nativeHost.runtime==null && nativeHost.erases==0 && nativeHost.circles==1 && nativeHost.syncs==1,"native stop cleanup incorrect");
  check(YsmSpellHints.clears==1 && ignored.runtime!=null,"stop cleaned unrelated host or leaked hints");
  check(Access.stop(server,id,true)==0,"stopped runtimes counted twice");
  driver.runtime=old;nativeHost.runtime=old;
  check(Access.stop(server,id,true)==2 && driver.eraseRequested,"erasing stop missed driver");
  check(MobSpellManager.getDriver(mob)==null && nativeHost.erases==1,"erasing stop did not remove driver/erase native bullets");
  try{Access.reapply(server,other,true);throw new AssertionError("unknown spell accepted");}catch(IllegalArgumentException expected){}
  System.out.println("PASS: native/driver reapply and stop across dimensions, clear/drain flags, cleanup, unrelated hosts");
 }
}
'''.replace('METHODS', methods).replace('STOP_HOST', stop_host)
    with tempfile.TemporaryDirectory(prefix='gd-spell-host-routing-') as directory:
        root = Path(directory)
        path = root / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(root), str(path)], check=True)
        subprocess.run(['java', '-cp', str(root), 'Check'], check=True)


if __name__ == '__main__':
    main()
