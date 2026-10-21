"""Execute production graze settlement and API hook bodies with narrow adapters.

Does not launch Minecraft or verify Mixin transformation/collision geometry.
"""
from pathlib import Path
import subprocess
import sys
import tempfile
sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method


def main():
    base = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'
    helper = (base / 'content/capability/GrazeHelper.java').read_text('utf-8')
    cap = (base / 'content/capability/GrazeCapability.java').read_text('utf-8')
    mixin = (base / 'mixin/DanmakuApiGrazeHelperMixin.java').read_text('utf-8')
    methods = '\n'.join(method(helper, s) for s in (
        'public static void graze(', 'public static boolean forbidItemDanmaku(',
        'public static boolean isPlayerSpellBeingCast(',))
    hooks = '\n'.join(method(mixin, s).replace('private static', 'static') for s in (
        'private static void gd$graze(', 'private static void gd$forbidItemFire('))
    hooks = hooks.replace('vibe.liteming.gensokyodanmaku.content.capability.', '')
    java = r'''
class Level {boolean client;boolean isClientSide(){return client;}}
class Player {final Level level=new Level();final GrazeCapability cap=new GrazeCapability(this);
 int tickCount=1;boolean beaten,containerSpell;Level level(){return level;}}
class ServerPlayer extends Player {int sounds;}
interface GrazingEntity {}
class DanmakuGrazeEvent {final Player player;final GrazingEntity projectile;
 DanmakuGrazeEvent(Player p,GrazingEntity e){player=p;projectile=e;}
 boolean isCanceled(){return NeoForge.EVENT_BUS.cancel;}}
class NeoForge {static final Bus EVENT_BUS=new Bus();static class Bus {
 boolean cancel;int posts;DanmakuGrazeEvent last;
 DanmakuGrazeEvent post(DanmakuGrazeEvent e){posts++;return last=e;}}}
class GensokyoDanmaku {static final Handler HANDLER=new Handler();static class Handler {
 void toClientPlayer(GrazeHelper.GrazeToClient packet,ServerPlayer p){
  if(packet.type()!=0)throw new AssertionError("wrong feedback");p.sounds++;}}}
class SpellContainer {static boolean hasActiveSpellCard(Player p){return p.containerSpell;}}
class GrazeCapability {static final Holder HOLDER=new Holder();static class Holder {
 GrazeCapability get(Player p){return p.cap;}}
 final Player player;GrazeCapability(Player p){player=p;}
 static final int GRAZE_CACHE=100;int tempGraze,lastGraze;boolean invul,weak,spell;
 boolean isInvul(){return invul;}boolean isWeak(){return weak;}
 boolean isPlayerSpellActive(){return spell;}
 CAP_GRAZE
}
class GrazeHelper {record GrazeToClient(int type){}
 static boolean forbidDanmaku(Player p){return p.beaten;}
 HELPER
}
class CallbackInfo {boolean canceled;void cancel(){canceled=true;}}
class CallbackInfoReturnable<T> {T value;void setReturnValue(T v){value=v;}}
public class CheckGrazeEntry {
 HOOKS
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void graze(Player p,GrazingEntity e){var ci=new CallbackInfo();gd$graze(p,e,ci);
  check(ci.canceled,"API graze not replaced");}
 static boolean forbidden(Player p){var ci=new CallbackInfoReturnable<Boolean>();
  gd$forbidItemFire(p,ci);return ci.value;}
 public static void main(String[] args){
  ServerPlayer a=new ServerPlayer(),b=new ServerPlayer();GrazingEntity shot=new GrazingEntity(){};
  graze(a,shot);graze(a,shot);
  check(a.cap.tempGraze==2 && a.sounds==1,"same-tick grazes lost or duplicated sound");
  check(b.cap.tempGraze==0 && b.sounds==0,"graze credited other player");
  check(NeoForge.EVENT_BUS.last.player==a && NeoForge.EVENT_BUS.last.projectile==shot,"event lost context");
  a.tickCount++;graze(a,shot);check(a.sounds==2,"next tick feedback missing");
  NeoForge.EVENT_BUS.cancel=true;graze(a,shot);
  check(a.cap.tempGraze==3 && a.sounds==2,"canceled graze settled");
  NeoForge.EVENT_BUS.cancel=false;a.cap.invul=true;int events=NeoForge.EVENT_BUS.posts;
  graze(a,shot);check(NeoForge.EVENT_BUS.posts==events && a.cap.tempGraze==3,"invul graze posted event");
  a.cap.invul=false;a.level.client=true;graze(a,shot);
  check(NeoForge.EVENT_BUS.posts==events && a.cap.tempGraze==3,"client settled graze");
  a.level.client=false;a.cap.tempGraze=100;a.tickCount++;graze(a,shot);
  check(a.cap.tempGraze==100,"graze cache cap lost");
  check(!forbidden(b),"idle fire blocked");
  b.beaten=true;check(forbidden(b),"beaten fire allowed");b.beaten=false;
  b.cap.invul=true;check(forbidden(b),"invul fire allowed");b.cap.invul=false;
  b.cap.weak=true;check(forbidden(b),"weak fire allowed");b.cap.weak=false;
  b.cap.spell=true;check(forbidden(b),"cap spell fire allowed");b.cap.spell=false;
  b.containerSpell=true;check(forbidden(b),"container spell fire allowed");b.containerSpell=false;
  check(!forbidden(b),"fire did not resume");
  System.out.println("PASS: authoritative graze events/resources/feedback and native item-fire locks");
 }
}
'''
    java = java.replace('CAP_GRAZE', method(cap, 'public boolean graze('))
    java = java.replace('HELPER', methods).replace('HOOKS', hooks)
    with tempfile.TemporaryDirectory(prefix='gd-graze-entry-') as directory:
        path = Path(directory) / 'CheckGrazeEntry.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckGrazeEntry'], check=True)


if __name__ == '__main__':
    main()
