"""Exercise production batching/holder code with narrow transport adapters (no game launch)."""
from pathlib import Path
import re
import subprocess
import tempfile
ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def source(name):
    text = (ROOT / name).read_text(encoding="utf-8")
    return re.sub(r"(?m)^(?:package|import) .+;\s*", "", text)


def main():
    for name in ("content/entity/danmaku/DanmakuProxyEntity.java",
                 "content/entity/danmaku/EntitySpellProxyEntity.java"):
        text = (ROOT / name).read_text(encoding="utf-8")
        if "danmakuHolder.tickDanmaku(this, this)" not in text:
            raise AssertionError(f"{name}: virtual collision cache must use the EntityCachingUser identity")

    network = source("content/entity/danmaku/DanmakuNetwork.java").replace("public final class", "final class")
    holder = source("content/entity/danmaku/VirtualDanmakuHolder.java").replace("public class", "class")
    holder = holder.replace("dev.xkmc.fastprojectileapi.collision.UserCacheHolder", "UserCacheHolder").replace("net.minecraft.world.phys.Vec3", "Vec3")
    java = r'''
import java.util.*;
class Vec3 { double distanceToSqr(Vec3 p){return 0;} }
class Entity {int id; Entity(int id){this.id=id;} int getId(){return id;}}
class LivingEntity extends Entity {
 final ServerLevel level; LivingEntity(ServerLevel level){super(-1);this.level=level;}
 ServerLevel level(){return level;} Object blockPosition(){return this;} Object registryAccess(){return this;}
}
class Player extends LivingEntity {final boolean friendly;Player(ServerLevel l,boolean f){super(l);friendly=f;}}
class ServerLevel {
 final List<Player> viewers=new ArrayList<>();
 ServerLevel getChunkSource(){return this;} final ServerLevel chunkMap=this;
 List<Player> getPlayers(ChunkPos p,boolean boundary){return viewers;}
}
class ChunkPos {ChunkPos(Object p){}}
class SimplifiedProjectile extends Entity {
 int tickCount;boolean valid=true,kill;Runnable action;SimplifiedProjectile(int id){super(id);}
 Entity getOwner(){return null;}
 boolean isValid(){return valid;} void markErased(boolean k){valid=false;kill=k;}
 void setOldPosAndRot(){} void tick(){if(action!=null)action.run();} void poof(){}
 Vec3 position(){return new Vec3();}
}
class IDanmakuEntity {static boolean canHurt(LivingEntity host,Player p){return !p.friendly;}}
record DanmakuToClientPacket(Integer[] entities,byte[] data,boolean friendly) {
 static int builds;
 static DanmakuToClientPacket of(Object access,List<SimplifiedProjectile> p,boolean f){
  builds++;return new DanmakuToClientPacket(p.stream().map(Entity::getId).toArray(Integer[]::new),new byte[0],f);
 }
}
record BatchEraseDanmakuToClient(int[] ids,boolean kill) {}
class Handler {
 record Delivery(Object packet,Player recipient){}
 final List<Delivery> sent=new ArrayList<>();
 void toClientPlayer(Object p,Player who){sent.add(new Delivery(p,who));}
}
class DanmakuAPI {static final Handler HANDLER=new Handler();}
class GensokyoDanmaku {static final Handler HANDLER=new Handler();}
class IntArrayList {
 final List<Integer> data=new ArrayList<>();void add(int i){data.add(i);}int size(){return data.size();}
 boolean isEmpty(){return data.isEmpty();}int[] toIntArray(){return data.stream().mapToInt(i->i).toArray();}void clear(){data.clear();}
}
class UserCacheHolder { Object get(ServerLevel level,LivingEntity owner){return this;} }
interface RetainedDanmakuOwner { void retainOwnerAfterRemoval(); static void retain(SimplifiedProjectile projectile){} }
class LaserProjectionToClient {static void send(LivingEntity host,List<SimplifiedProjectile> p){}}
class DanmakuMotionToClient {static void send(LivingEntity host,List<SimplifiedProjectile> p){}}
NETWORK
HOLDER
public class CheckDanmakuNetwork {
 static void check(boolean p,String why){if(!p)throw new AssertionError(why);}
 public static void main(String[] args){
  var level=new ServerLevel();var hostile=new Player(level,false);var friendly=new Player(level,true);
  level.viewers.add(hostile);level.viewers.add(friendly);var host=new LivingEntity(level);
  for(int n:new int[]{0,1,1999,2000,2001,80000}){
   var list=new ArrayList<SimplifiedProjectile>();for(int i=0;i<n;i++)list.add(new SimplifiedProjectile(i));
   DanmakuAPI.HANDLER.sent.clear();DanmakuToClientPacket.builds=0;DanmakuNetwork.send(host,list);
   int expected=(n+1999)/2000;
   check(DanmakuToClientPacket.builds==expected,"spawn data serialized once per recipient instead of per batch");
   check(DanmakuAPI.HANDLER.sent.size()==expected*2,"packet count");
   for(var player:level.viewers){
    int next=0;
    for(var delivery:DanmakuAPI.HANDLER.sent)if(delivery.recipient()==player){
     var packet=(DanmakuToClientPacket)delivery.packet();
     check(packet.entities().length>0&&packet.entities().length<=2000,"unbounded/empty packet");
     check(packet.friendly()==player.friendly,"recipient friendliness changed");
     for(int id:packet.entities())check(id==next++,"lost, duplicated or reordered projectile");
    }
    check(next==n,"incomplete batch");
   }
  }
  var holder=new VirtualDanmakuHolder();
  for(int i=0;i<80000;i++)holder.shoot(new SimplifiedProjectile(i));
  holder.tickDanmaku(host,host);GensokyoDanmaku.HANDLER.sent.clear();holder.erase(host,hostile);
  check(holder.isEmpty(),"clear left server projectiles");
  int received=0;
  for(var delivery:GensokyoDanmaku.HANDLER.sent)if(delivery.recipient()==hostile){
   var packet=(BatchEraseDanmakuToClient)delivery.packet();
   check(packet.kill(),"kill disposition lost beyond first 64 entries");
   check(packet.ids().length<=2000,"unbounded clear");
   for(int id:packet.ids())check(id==received++,"clear lost/reordered ID");
  }
  check(received==80000,"incomplete clear");
  GensokyoDanmaku.HANDLER.sent.clear();holder.shoot(new SimplifiedProjectile(90000));
  holder.cleanup(host);check(!((BatchEraseDanmakuToClient)GensokyoDanmaku.HANDLER.sent.getFirst().packet()).kill(),"discard became kill");
  GensokyoDanmaku.HANDLER.sent.clear();var shot=new SimplifiedProjectile(90001);
  shot.action=()->shot.markErased(false);holder.shoot(shot);holder.tickDanmaku(host,host);
  check(holder.isEmpty()&&!GensokyoDanmaku.HANDLER.sent.isEmpty(),"tick expiry not flushed");
  level.viewers.clear();DanmakuToClientPacket.builds=0;DanmakuNetwork.send(host,List.of(new SimplifiedProjectile(0)));
  check(DanmakuToClientPacket.builds==0,"encoded batch without viewers");
  System.out.println("PASS: 80k spawns/clears; packet boundaries; order/completeness; per-viewer friendliness; shared serialization; kill/discard; tick-end expiry; no-viewer fast path");
 }
}
'''
    java = java.replace("NETWORK", network).replace("HOLDER", holder)
    with tempfile.TemporaryDirectory(prefix="gd-network-") as directory:
        path = Path(directory) / "CheckDanmakuNetwork.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckDanmakuNetwork"], check=True)


if __name__ == "__main__":
    main()

