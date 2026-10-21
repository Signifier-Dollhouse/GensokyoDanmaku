"""Execute production spell/HUD cache methods with small client-world adapters.

Checks session clear and world identity; does not exercise GUI drawing or transport.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]


def main():
    source = (ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/capability/PvpDanmakuStatusOverlay.java').read_text('utf-8')
    methods = '\n'.join(method(source, signature) for signature in (
        'private static void checkLevel()',
        'public static void update(PvpDanmakuStatusToClient packet)',
        'public record SpellProgress(',
        'private static int clientTick()',
        'public static SpellProgress spellProgress(int entityId)',
        'private record Status(',
    ))
    java = r'''
import java.util.*;
class ClientLevel {}
class Player {int tickCount=30;}
class Minecraft {
 static final Minecraft INSTANCE=new Minecraft();ClientLevel level=new ClientLevel();Player player=new Player();
 static Minecraft getInstance(){return INSTANCE;}
}
class Util {static long getMillis(){return 100;}}
record PvpDanmakuStatusToClient(int entityId,boolean active,String name,int lives,int bombs,int power,
 int spellHealth,int spellMaxHealth,int spellElapsedTicks,int spellDurationTicks,int spellCompletedHealth,
 int[] spellHealthSegments,boolean showHud) {}
class Overlay {
 private static final Map<Integer,Status> STATUS=new LinkedHashMap<>();
 private static ClientLevel statusLevel;
 METHODS
 static int hudCount(){return (int)STATUS.values().stream().filter(Status::showHud).count();}
}
public class Check {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static PvpDanmakuStatusToClient status(int id,boolean active,boolean hud,int[] segments){
  return new PvpDanmakuStatusToClient(id,active,"name",5,10,100,40,50,20,200,0,segments,hud);
 }
 public static void main(String[] args){
  int[] hp={50,80};Overlay.update(status(1,true,false,hp));hp[0]=999;
  Overlay.update(status(2,true,true,new int[]{50}));
  check(Overlay.hudCount()==1,"mob status entered player HUD");
  check(Overlay.spellProgress(1).healthSegments()[0]==50,"incoming health plan not copied");
  var read=Overlay.spellProgress(1).healthSegments();read[0]=999;
  check(Overlay.spellProgress(1).healthSegments()[0]==50,"health plan exposed mutable array");
  Overlay.update(status(-1,false,false,new int[0]));
  check(Overlay.hudCount()==0 && Overlay.spellProgress(2)==null,"PvP clear did not remove PvP status");
  check(Overlay.spellProgress(1)!=null,"PvP clear erased unrelated mob spell circle");
  Overlay.update(status(1,false,false,new int[0]));check(Overlay.spellProgress(1)==null,"explicit mob clear failed");
  Overlay.update(status(1,true,false,new int[]{50}));Minecraft.INSTANCE.level=new ClientLevel();
  check(Overlay.spellProgress(1)==null,"dimension transition reused entity ID state");
  Overlay.update(status(1,true,false,new int[]{80}));Minecraft.INSTANCE.level=null;
  check(Overlay.spellProgress(1)==null,"disconnect leaked state");
  Minecraft.INSTANCE.level=new ClientLevel();Overlay.update(status(1,true,false,new int[]{80}));
  check(Overlay.spellProgress(1).healthSegments()[0]==80,"new world status not accepted");
  System.out.println("PASS: HUD isolation, session clear preserving mob rings, explicit clear, world identity and defensive health copies");
 }
}
'''.replace('METHODS', methods)
    with tempfile.TemporaryDirectory(prefix='gd-spell-status-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
