"""Run production bullet/laser owner methods against API-style removal lookup.

Checks DRAIN ownership and transfer wiring; not real serialization or networking.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def main():
    classes = []
    for name in ('RuntimeDanmakuBulletEntity', 'RuntimeDanmakuLaserEntity'):
        source = (BASE / f'content/entity/danmaku/{name}.java').read_text('utf-8')
        assert '@SerialField private boolean retainOwnerAfterRemoval;' in source
        methods = '\n'.join(method(source, signature) for signature in (
            'public void setOwner(Entity owner)',
            'public void retainOwnerAfterRemoval()',
            'public Entity getOwner()',
        ))
        classes.append(f'class {name} extends Projectile {{\n'
                       'boolean retainOwnerAfterRemoval;Entity retainedOwner;\n' + methods + '\n}')
    holder = (BASE / 'content/entity/danmaku/VirtualDanmakuHolder.java').read_text('utf-8')
    transfer = method(holder, 'public void transferTo(VirtualDanmakuHolder destination)')
    java = r'''
import java.util.*;
class Entity {boolean removed;}
class Projectile {
 Entity cached;void setOwner(Entity owner){if(owner!=null)cached=owner;}
 Entity getOwner(){return cached!=null && !cached.removed?cached:null;}
}
CLASSES
class RetainedDanmakuOwner {
 static void retain(Projectile projectile){
  if(projectile instanceof RuntimeDanmakuBulletEntity bullet)bullet.retainOwnerAfterRemoval();
  if(projectile instanceof RuntimeDanmakuLaserEntity laser)laser.retainOwnerAfterRemoval();
 }
}
class VirtualDanmakuHolder {
 final List<Projectile> allDanmakus=new ArrayList<>(),toBeSent=new ArrayList<>();
 List<Projectile> temp;boolean removeDanmaku;
 TRANSFER
}
public class Check {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  for(Projectile p:List.of(new RuntimeDanmakuBulletEntity(),new RuntimeDanmakuLaserEntity())){
   var original=new Entity();p.setOwner(original);original.removed=true;
   check(p.getOwner()==null,"normal lookup retained removed owner without opt-in");
   RetainedDanmakuOwner.retain(p);
   check(p.getOwner()==original,"death cleanup lost original owner");
   RetainedDanmakuOwner.retain(p);
   check(p.getOwner()==original,"repeated drain opt-in lost owner");
   var replacement=new Entity();p.setOwner(replacement);replacement.removed=true;
   check(p.getOwner()==replacement,"owner reassignment retained stale caster");
   p.setOwner(null);check(p.getOwner()==replacement,"null owner changed API contract");
  }
  var source=new VirtualDanmakuHolder();var destination=new VirtualDanmakuHolder();
  var owner=new Entity();var bullet=new RuntimeDanmakuBulletEntity();var laser=new RuntimeDanmakuLaserEntity();
  bullet.setOwner(owner);laser.setOwner(owner);owner.removed=true;
  source.allDanmakus.add(bullet);source.temp=new ArrayList<>(List.of(laser));source.toBeSent.add(laser);
  source.transferTo(destination);
  check(bullet.getOwner()==owner && laser.getOwner()==owner,"transfer failed to retain main/temporary owners");
  check(destination.allDanmakus.equals(List.of(bullet,laser)) && destination.toBeSent.equals(List.of(laser)),"transfer changed IDs/order or lost spawn queue");
  check(source.allDanmakus.isEmpty() && source.temp.isEmpty() && source.toBeSent.isEmpty() && source.removeDanmaku,"transfer left live source state");
  System.out.println("PASS: opt-in owner retention, late/repeated opt-in, reassignment, bullet/laser and holder transfer");
 }
}
'''.replace('CLASSES', '\n'.join(classes)).replace('TRANSFER', transfer)
    with tempfile.TemporaryDirectory(prefix='gd-retained-owner-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
