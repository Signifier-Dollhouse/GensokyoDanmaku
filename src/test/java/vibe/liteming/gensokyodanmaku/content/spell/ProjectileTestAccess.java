package vibe.liteming.gensokyodanmaku.content.spell;

import net.neoforged.accesstransformer.api.AccessTransformerEngine;
import org.antlr.v4.runtime.CharStreams;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;

import java.net.JarURLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Apply Fast Projectile API's own Entity access rules for a plain JavaExec without ModLauncher. */
public final class ProjectileTestAccess {
	public static void main(String[] args) throws Exception {
		var resource = Objects.requireNonNull(ClassLoader.getSystemResource(
				"dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.class"));
		var dependency = (JarURLConnection) resource.openConnection();
		var engine = AccessTransformerEngine.newEngine();
		try (var jar = dependency.getJarFile();
			 var rules = jar.getInputStream(jar.getJarEntry("META-INF/accesstransformer.cfg"))) {
			engine.loadAT(CharStreams.fromStream(rules));
		}
		String name = "net/minecraft/world/entity/Entity.class";
		var entity = new ClassNode();
		try (var stream = ClassLoader.getSystemResourceAsStream(name)) {
			new ClassReader(stream).accept(entity, 0);
		}
		engine.transform(entity, Type.getObjectType(entity.name));
		var writer = new ClassWriter(0);
		entity.accept(writer);
		Path output = Path.of(args[0], name);
		Files.createDirectories(output.getParent());
		Files.write(output, writer.toByteArray());
	}
}
