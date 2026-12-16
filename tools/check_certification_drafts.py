"""Run restored draft selection and start-packet code against narrow inventory/network adapters.
This does not start NeoForge or validate real client rendering/transport.
"""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method
from check_certification_migration import simple

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    service = (ROOT / "content/spell/certification/CertificationService.java").read_text(encoding="utf-8")
    selection = "\n".join(method(service, signature) for signature in (
        "public static ItemStack findUnfinishedDraft(", "private static ItemStack consumeDraft("))
    packet = (ROOT / "content/spell/certification/network/CertificationStartRequestToServer.java").read_text(encoding="utf-8")
    packet = re.sub(r"(?m)^(?:package|import) .+;\s*", "", packet)
    packet = packet.replace("public record CertificationStartRequestToServer", "record CertificationStartRequestToServer")
    java = r"""
import java.util.*;
@interface Nullable {}
interface SerialPacketBase<T> {void handle(Player player);}
class ResourceLocation {
 final String id;ResourceLocation(String id){this.id=id;}
 public boolean equals(Object o){return o instanceof ResourceLocation r && id.equals(r.id);}
 public int hashCode(){return id.hashCode();}
}
class ItemStack {
 static final ItemStack EMPTY=new ItemStack(null,null,null,false,false,0);
 final Object item;final ResourceLocation id;final SpellDraftBudget budget;final boolean complete,certified;int count;
 ItemStack(Object i,ResourceLocation id,SpellDraftBudget b,boolean complete,boolean certified,int count){this.item=i;this.id=id;this.budget=b;this.complete=complete;this.certified=certified;this.count=count;}
 Object getItem(){return item;}ItemStack copy(){return new ItemStack(item,id,budget,complete,certified,count);}
 void shrink(int n){count-=n;}boolean isEmpty(){return count<=0;}
}
class DynamicSpellItem {
 static boolean isComplete(ItemStack s){return s.complete;}
 static ResourceLocation getSpellId(ItemStack s){return s.id;}
 static SpellDraftBudget getDraftBudget(ItemStack s){return s.budget;}
 static void setCardFaceRefreshRequired(ItemStack s,boolean b){}
}
class CertifiedSpellValidator {static boolean isCertified(ItemStack s){return s.certified;}}
record SpellDraftBudget(int units){}
class Inventory {
 final List<ItemStack> items=new ArrayList<>();int getContainerSize(){return items.size();}
 ItemStack getItem(int slot){return items.get(slot);}
}
class Player {}
class ServerPlayer extends Player {
 final Inventory inv=new Inventory();final Object server=new Object();int messages;
 Inventory getInventory(){return inv;}void displayClientMessage(Object msg,boolean bar){messages++;}
}
class Definition {final ResourceLocation id;Definition(ResourceLocation id){this.id=id;}}
record Plan(Definition rootDefinition){}
record CertificationQuote(String quoteId,String definitionHash,Plan healthPlan){}
class CertificationManager {
 static final CertificationManager INSTANCE=new CertificationManager();
 final Map<ServerPlayer,CertificationQuote> quotes=new HashMap<>();
 String face;
 CertificationManager getActiveTrial(ServerPlayer p){return this;}
 void setSnapshotHash(String hash){face=hash;}
 CertificationQuote getQuote(ServerPlayer p){return quotes.get(p);}
}
class YHLangData {
 static final Text CERT_START_FAIL=new Text(),CERT_START_QUOTE_EXPIRED=new Text(),CERT_START_REJECTED=new Text();
 static class Text {Object get(Object... args){return this;}}
}
class CertifiedSpellStorage {
 static int saves;static byte[] bytes;
 static String saveSnapshotBytes(Object server,byte[] png){saves++;bytes=png;return "photo";}
}
class CertificationService {
 static int starts;static boolean accepted=true;
 static boolean start(ServerPlayer p,CertificationQuote q){starts++;return accepted;}
 static ItemStack take(ServerPlayer p,ResourceLocation id,SpellDraftBudget budget){return consumeDraft(p,id,budget);}
 SELECTION
}
PACKET
public class CheckCertificationDrafts {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  var id=new ResourceLocation("alice:test");var other=new ResourceLocation("bob:test");var budget=new SpellDraftBudget(10);
  var p=new ServerPlayer();
  p.inv.items.add(new ItemStack(new DynamicSpellItem(),null,budget,false,false,1));
  p.inv.items.add(new ItemStack(new DynamicSpellItem(),other,budget,false,false,1));
  p.inv.items.add(new ItemStack(new DynamicSpellItem(),id,budget,true,false,1));
  p.inv.items.add(new ItemStack(new DynamicSpellItem(),id,budget,false,true,1));
  check(CertificationService.findUnfinishedDraft(p,id).isEmpty(),"blank, foreign, complete or certified card matched a draft");
  var valid=new ItemStack(new DynamicSpellItem(),id,budget,false,false,1);p.inv.items.add(valid);
  check(CertificationService.findUnfinishedDraft(p,id)==valid,"matching draft not selected");
  check(CertificationService.take(p,id,new SpellDraftBudget(9))==null && valid.count==1,"changed quote budget consumed card");
  var taken=CertificationService.take(p,id,budget);
  check(taken!=null && taken.count==1 && valid.count==0,"matching card not removed for trial");
  check(p.inv.items.get(0).count==1 && p.inv.items.get(1).count==1,"trial consumed unrelated card");
  check(CertificationService.findUnfinishedDraft(p,null).isEmpty(),"missing definition matched draft");
  var q=new CertificationQuote("quote","hash",new Plan(new Definition(id)));CertificationManager.INSTANCE.quotes.put(p,q);
  byte[] png=new byte[70000];new Random(7).nextBytes(png);
  var chunks=new CertificationStartRequestToServer("quote",png,true).chunks();
  check(chunks.size()>1,"large card face was not split");
  for(int i=0;i<chunks.size()-1;i++){
   check(chunks.get(i).snapshotPng().length<=16384,"oversized serverbound chunk");chunks.get(i).handle(p);
  }
  check(CertificationService.starts==0 && CertifiedSpellStorage.saves==0,"incomplete upload started trial");
  var stranger=new ServerPlayer();chunks.get(chunks.size()-1).handle(stranger);
  check(CertificationService.starts==0 && stranger.messages==1,"quote upload leaked to another player");
  chunks.get(chunks.size()-1).handle(p);
  check(CertificationService.starts==1 && CertifiedSpellStorage.saves==1 && "photo".equals(CertificationManager.INSTANCE.face) && Arrays.equals(png,CertifiedSpellStorage.bytes),"snapshot assembly/start transaction corrupted card face");
  new CertificationStartRequestToServer("expired").handle(p);
  check(CertificationService.starts==1 && p.messages==1,"stale quote started trial or omitted message");
  CertificationService.accepted=false;
  new CertificationStartRequestToServer("quote",new byte[]{1,2,3}).handle(p);
  check(CertificationService.starts==2 && CertifiedSpellStorage.saves==1 && p.messages==2,"rejected start saved face or omitted message");
  System.out.println("PASS: exact draft binding/budget, unrelated-card preservation, consume-copy, snapshot chunk assembly, player isolation, stale/rejected quote feedback");
 }
}
""".replace("SELECTION", simple(selection)).replace("PACKET", packet)
    with tempfile.TemporaryDirectory(prefix="gd-cert-drafts-") as directory:
        path = Path(directory) / "CheckCertificationDrafts.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckCertificationDrafts"], check=True)


if __name__ == "__main__":
    main()
