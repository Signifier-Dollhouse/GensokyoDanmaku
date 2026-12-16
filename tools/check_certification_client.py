"""Exercise the real certification cache with clock/client adapters, without a game."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = 'vibe/liteming/gensokyodanmaku/content/spell/certification/'
SOURCES = {
    'net/minecraft/Util.java': 'package net.minecraft; public class Util {public static long now; public static long getMillis(){return now;}}',
    'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public class Minecraft {static final Minecraft INSTANCE=new Minecraft();
public static Minecraft getInstance(){return INSTANCE;} public Player player=new Player();
public static class Player {public int tickCount=12; public void displayClientMessage(Object c,boolean b){}}}''',
    'net/minecraft/network/chat/Component.java': 'package net.minecraft.network.chat; public class Component {public static Component translatable(String s,Object... args){return new Component();}}',
    'org/jetbrains/annotations/Nullable.java': 'package org.jetbrains.annotations; public @interface Nullable {}',
    PREFIX+'network/CertificationQuoteToClient.java': 'package vibe.liteming.gensokyodanmaku.content.spell.certification.network; public record CertificationQuoteToClient(String spellId,long requestId) {}',
    'CheckCertification.java': '''import net.minecraft.Util;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.*;
public class CheckCertification {
static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
static void state(int id,String state,boolean mine){CertificationClientHandler.acceptState(id,state,1,20,10,9,10,0,new int[]{10},"HIT",mine);}
public static void main(String[] args){
check(!CertificationClientHandler.shouldShowSuccess()&&!CertificationClientHandler.shouldShowFailure(),"empty cache shows result");
Util.now=100; state(1,"SUCCESS",true);
check(CertificationClientHandler.shouldShowSuccess()&&!CertificationClientHandler.shouldShowFailure(),"success window wrong");
Util.now=5000;state(1,"SUCCESS",true);Util.now=5100;
check(!CertificationClientHandler.shouldShowSuccess(),"duplicate sync extended result window");
state(2,"SUCCESS",true);check(CertificationClientHandler.shouldShowSuccess(),"new trial did not restart result window");
state(2,"FAILED",true);check(CertificationClientHandler.shouldShowFailure()&&!CertificationClientHandler.shouldShowSuccess(),"failure window wrong");
Util.now+=5000;state(2,"FAILED",true);check(!CertificationClientHandler.shouldShowFailure(),"failure sync restarted window");
state(2,"ACTIVE",true);check(!CertificationClientHandler.shouldShowFailure(),"new active trial retained failure");
state(2,"SYSTEM_ERROR",true);check(CertificationClientHandler.shouldShowFailure(),"system error not shown");
state(3,"SUCCESS",false);check(CertificationClientHandler.getMyState().entityId()==2,"observer overwrote own result");
int[] segments={3,7};CertificationClientHandler.acceptState(4,"ACTIVE",1,20,10,9,10,0,segments,null,false);
segments[0]=99;var cached=CertificationClientHandler.getState(4);
check(cached.healthSegments()[0]==3,"caller changed cached health segments");
cached.healthSegments()[0]=99;check(cached.healthSegments()[0]==3,"accessor leaked segments");
long first=CertificationClientHandler.beginQuoteRequest("gd:first");
var initial=new CertificationQuoteToClient("gd:first",first);
CertificationClientHandler.acceptQuote(initial);
check(CertificationClientHandler.getPendingQuote()==initial,"matching quote lost");
long retry=CertificationClientHandler.beginQuoteRequest("gd:first");
check(CertificationClientHandler.getPendingQuote()==null,"retry retained a usable old price");
CertificationClientHandler.acceptQuote(initial);
CertificationClientHandler.acceptQuote(new CertificationQuoteToClient("gd:other",retry));
CertificationClientHandler.rejectQuote("gd:first",first,"late");
check(CertificationClientHandler.getQuoteError()==null,"late error invalidated the retry");
check(CertificationClientHandler.getPendingQuote()==null,"late or wrong-card quote accepted");
var latest=new CertificationQuoteToClient("gd:first",retry);
CertificationClientHandler.acceptQuote(latest);
CertificationClientHandler.acceptQuote(initial);
check(CertificationClientHandler.getPendingQuote()==latest,"stale reply replaced the latest quote");
long closed=CertificationClientHandler.beginQuoteRequest("gd:other");
CertificationClientHandler.clearPendingQuote();
CertificationClientHandler.acceptQuote(new CertificationQuoteToClient("gd:other",closed));
check(CertificationClientHandler.getPendingQuote()==null,"close retained an in-flight quote");
long rejected=CertificationClientHandler.beginQuoteRequest("gd:other");
CertificationClientHandler.rejectQuote("gd:other",rejected,"missing_draft");
CertificationClientHandler.acceptQuote(new CertificationQuoteToClient("gd:other",rejected));
check(CertificationClientHandler.getQuoteError()!=null&&CertificationClientHandler.getPendingQuote()==null,"failed quote became usable");
long logout=CertificationClientHandler.beginQuoteRequest("gd:first");
check(CertificationClientHandler.getQuoteError()==null,"retry retained error");
CertificationClientHandler.clear();
CertificationClientHandler.acceptQuote(new CertificationQuoteToClient("gd:first",logout));
check(CertificationClientHandler.getState(4)==null&&CertificationClientHandler.getMyState()==null&&CertificationClientHandler.getPendingQuote()==null&&CertificationClientHandler.getReceivedTick(4)==0,"logout left cached state");
check(!CertificationClientHandler.shouldShowSuccess()&&!CertificationClientHandler.shouldShowFailure(),"logout left terminal window");
System.out.println("PASS: certification quote correlation, retry/close, transition timing, trial identity, segment ownership and session reset");
}}''',
}


def main():
    with tempfile.TemporaryDirectory(prefix='gd-cert-client-') as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding='utf-8')
            files.append(str(path))
        for name in ['CertificationState.java', 'network/CertificationClientHandler.java']:
            files.append(str(ROOT / 'src/main/java' / PREFIX / name))
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(root/'classes'), *files], check=True)
        subprocess.run(['java', '-cp', str(root/'classes'), 'CheckCertification'], check=True)
    events = (ROOT/'src/main/java/vibe/liteming/gensokyodanmaku/events/ClientEventHandlers.java').read_text('utf-8')
    assert 'onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event)' in events
    assert 'CertificationClientHandler.clear();' in events


if __name__ == '__main__':
    main()
