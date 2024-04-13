package aeonics;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.sql.DriverManager;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import aeonics.data.Data;
import aeonics.dynamic.Dynamic;
import aeonics.entity.Destination;
import aeonics.entity.Entity;
import aeonics.entity.Flow;
import aeonics.entity.Message;
import aeonics.entity.Origin;
import aeonics.entity.Queue;
import aeonics.entity.Action;
import aeonics.entity.Database;
import aeonics.entity.Registry;
import aeonics.entity.Storage;
import aeonics.entity.Topic;
import aeonics.entity.security.Policy;
import aeonics.entity.security.Provider;
import aeonics.entity.security.Role;
import aeonics.entity.security.Rule;
import aeonics.entity.security.Token;
import aeonics.entity.security.User;
import aeonics.manager.Executor;
import aeonics.manager.Logger;
import aeonics.manager.Manager;
import aeonics.manager.Network;
import aeonics.manager.Network.SecurityOptions;
import aeonics.manager.Scheduler;
import aeonics.manager.Security;
import aeonics.template.Factory;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Template;
import aeonics.util.Json;

public class Main 
{
	public abstract static class Animal extends Entity
	{
		public abstract String shout();
	}
	
	public static void main(String[] args)
	{
		try
		{
			// temporary logger 
			Manager.set(Logger.class, new Logger()
			{
				protected void handle(int level, String type, String message, Object... params)
				{
					System.out.println(toJson(level, type, message, params));
				}
			});
			
			System.setProperty("manager.logger.level", "500");
			/*Registry.add(Manager.set(Executor.class,   Factory.add(new DefaultExecutor())  .build(null)));
			Registry.add(Manager.set(Config.class,     Factory.add(new DefaultConfig())    .build(null)));
			Registry.add(Manager.replace(Logger.class, Factory.add(new DefaultLogger())    .build(null)));
			Registry.add(Manager.set(Vault.class,      Factory.add(new DefaultVault())     .build(null)));
			Registry.add(Manager.set(Monitor.class,    Factory.add(new DefaultMonitor())   .build(Data.map().put("enabled", "false"))));
			Registry.add(Manager.set(Scheduler.class,  Factory.add(new DefaultScheduler()) .build(null)));
			Registry.add(Manager.set(Timeout.class,    Factory.add(new DefaultTimeout())   .build(null)));
			Registry.add(Manager.set(Network.class,    Factory.add(new DefaultNetwork())   .build(null)));
			Registry.add(Manager.set(Security.class,   Factory.add(new DefaultSecurity())  .build(null)));
			Registry.add(Manager.set(Translator.class, Factory.add(new DefaultTranslator()).build(null)));
				*/
			
			Registry.of(Policy.class).put(
				Factory.of(Policy.class).put(new Policy.Allow().template()).build(
					Data.map().put("scope", "topic").put("rule",
						Data.list().add(
							Data.map().put("id", Registry.of(Rule.class).put(
								Factory.of(Rule.class).put(new Rule.MatchAll().template()).build(
										Data.map()
									)
								).id()
							)
						)
					)
				)
			);
			
			//Dispatcher w = new Dispatcher();
			//w.initialize("", null, false);
			//Factory.add(Registry.add(Manager.set(Dispatcher.class, w)));
			//Factory.add(new Dynamic<Item<?>>().template());
			
			//m1(); // dynamic
			//m2(); // basic queue
			//m3(); // scheduler
			//m4(); // basic http
			//m5(); // basic https
			//m6("", Topic.Type::matches); // binding 
			//m6("!", Topic.Type::matches); // binding
			//m7(); // http with queue
			//m8(); // async task
			//m9(); // json escape
			//m10(); // json benchmark
			//m11(); // encrypt
			//m12(); // security
			//m13(); // storage
			//m14(); // database
		}
		catch(Exception e)
		{
			e.printStackTrace();
		}
	}
	
	public static void m14() throws Exception
	{
		class Mysql extends Database
		{
			class Impl extends Database.Type
			{
				{
					try { Class.forName("org.mariadb.jdbc.Driver"); }
					catch(ClassNotFoundException e)
					{
						System.out.println("No driver");
					}
				}
				protected PooledConnection connection() 
				{
					try { return new PooledConnection(this, DriverManager.getConnection(valueOf("jdbc").asString())); }
					catch(Exception e) { throw new RuntimeException(e); }
				}
			}
			
			public Class<? extends Database.Type> entity() { return Impl.class; }
			
			@SuppressWarnings({ "unchecked", "rawtypes" })
			public Template<? extends Database.Type> template()
			{
				return super.template()
					.creator((Supplier) Impl::new)
					.add(new Parameter("jdbc"));
			}
		}
		
		Database.Type db = Registry.add(Factory.add(new Mysql()).build(Data.map().put("size", 3).put("jdbc", "jdbc:mariadb://localhost:3306/salesmanager?user=testuser&password=password")));
		
		System.out.println(db.query("SELECT 'foo' as bar FROM DUAL"));
		long start = System.nanoTime();
		Data schema = db.schema();
		System.out.println(">>> " + (System.nanoTime() - start));
		
		for( Data table : schema )
			System.out.println(">> " + table);
		
	}
	
	public static void m13() throws Exception
	{
		class FileStorage extends Storage
		{
			class Impl extends Storage.Type
			{
				private Path root = null;
				
				private Path path(String path)
				{
					Path p = root.resolve(path).normalize();
					if( !p.startsWith(root) ) throw new IllegalArgumentException("Path outside of root directory");
					return p;
				}
				
				public void put(String path, byte[] content)
				{
					Path p = path(path);
					try
					{
						Files.createDirectories(p.getParent());
						Files.write(p, content);
					}
					catch(Exception e) { throw new RuntimeException(e); }
				}

				public byte[] get(String path)
				{
					Path p = path(path);
					try
					{
						return Files.readAllBytes(p);
					}
					catch(Exception e) { throw new RuntimeException(e); }
				}

				public boolean contains(String path)
				{
					Path p = path(path);
					return Files.isRegularFile(p);
				}

				public void remove(String path)
				{
					Path p = path(path);
					if( Files.isRegularFile(p) )
					{
						try { Files.delete(p); }
						catch(Exception e) { throw new RuntimeException(e); }
					}
					else
					{
						try( Stream<Path> files = Files.walk(p) )
						{
							files
								.filter((f) -> { return !f.equals(root); })
								.map(Path::toFile)
						        .sorted(Comparator.reverseOrder())
						        .forEach(java.io.File::delete);
						}
						catch(Exception e) { throw new RuntimeException(e); }
					}
				}

				public Collection<String> list(String path) 
				{
					Path p = path(path);
					Collection<String> paths = new LinkedList<String>();
					
					if( Files.isRegularFile(p) )
					{
						paths.add(root.relativize(p).toString());
					}
					else
					{
						try( Stream<Path> files = Files.walk(p) )
						{
							files
								.filter(Files::isRegularFile)
								.forEach((f) -> paths.add(root.relativize(f).toString()));
						}
						catch(Exception e) { throw new RuntimeException(e); }
					}
					return paths;
				}

				public Collection<String> tree(String path) 
				{
					Path p = path(path);
					Collection<String> paths = new LinkedList<String>();
					
					if( Files.isRegularFile(p) ) return paths;
					else
					{
						try( Stream<Path> files = Files.list(p) )
						{
							files
								.forEach((f) -> {
									if( Files.isRegularFile(f) )
										paths.add(p.relativize(f).toString());
									else
										paths.add(p.relativize(f).toString() + java.io.File.separator);
								});
						}
						catch(Exception e) { throw new RuntimeException(e); }
					}
					return paths;
				}

				public void clear()
				{
					try( Stream<Path> files = Files.walk(root) )
					{
						files
							.filter((p) -> { return !p.equals(root); })
					        .map(Path::toFile)
					        .sorted(Comparator.reverseOrder())
					        .forEach(java.io.File::delete);
					}
					catch(Exception e) { throw new RuntimeException(e); }
				}
			}
			
			public Class<? extends Storage.Type> entity() { return Impl.class; }
			
			@SuppressWarnings({ "unchecked", "rawtypes" })
			public Template<? extends Storage.Type> template()
			{
				return super.template()
					.creator((Supplier) Impl::new)
					.add(new Parameter("root"))
					.builder((data, instance) -> 
					{
						((Impl)instance).root = Paths.get(((Data)data).asString("root"));
					});
			}
		}
		
		Storage.Type storage = Registry.add(Factory.add(new FileStorage()).build(Data.map().put("root", "D:\\tmp\\aaa")));
		
		String data = "hello world";
		storage.put("file.txt", data);
		System.out.println("EXISTS : " + storage.contains("file.txt"));
		String content = storage.getString("file.txt");
		System.out.println("MATCH : " + data.equals(content));
		storage.remove("file.txt");
		System.out.println("EXISTS : " + storage.contains("file.txt"));
	}
	
	public static void m12() throws Exception
	{
		Provider.Type p = Registry.of(Provider.class).put(
			Factory.of(Provider.class).put(new Provider.Local().template()).build(
				Data.map().put("active", true).put("automatic", true)
			)
		);
		
		Role.Type r = Registry.of(Role.class).put(
			Factory.of(Role.class).put(new Role().template()).build(
				Data.map().put("name", "aeonics")
			)
		);
		
		User.Type u = Registry.of(User.class).put(
			Factory.of(User.class).put(new User().template()).build(
				Data.map().put("__id", "simon@aeonics.be").put("active", true).put("roles", 
					Data.list().add(
						Data.map().put("id", r.id())
					)
				)
			)
		);
		
		p.authenticate(Data.map().put("username", u.id()).put("password", "azerty12345"));
		
		Rule.Type rule = Registry.of(Rule.class).put(
			Factory.of(Rule.class).put(new Rule.MatchAll().template()).build(
				Data.map()
			)
		);
		
		Registry.of(Policy.class).put(
			Factory.of(Policy.class).put(new Policy.TargetedAllow().template()).build(
				Data.map().put("roles", 
						Data.list().add(
							Data.map().put("id", r.id())
						)
					).put("rule",
						Data.list().add(
							Data.map().put("id", rule.id())
						)
					).put("scope", "aeonics")
			)
		);
		
		for( Provider.Type provider : Manager.of(Security.class).providers("simon@aeonics.be") )
		{
			System.out.println("> provider " + provider.id());
			User.Type user = Manager.of(Security.class).authenticate(provider, Data.map().put("username", "simon@aeonics.be").put("password", "azerty12345"));
			System.out.println("\tuser match: " + (user == u));
			
			Token t = Manager.of(Security.class).generateToken(user, 0, false, "aeonics");
			Token t2 = Manager.of(Security.class).authenticate(t.value(), false);
			System.out.println("\ttoken match: " + (t == t2));
			
			boolean granted = Manager.of(Security.class).granted(t2.user(), "aeonics", null);
			System.out.println("\tgranted: " + granted);
		}
	}
	
	public static void m11() throws Exception
	{
		//String text = "the lazy brown fox jumps over the fence";
		byte[] text = Files.readAllBytes(Paths.get("D:\\Pictures\\2594326010_1c77dbd2b1_b.jpg"));
		byte[] key = "S0meP@s$woRd".getBytes();
		
		System.out.println("text len : " + text.length);
		System.out.println("key len : " + key.length);
		
		String hash = Manager.of(Security.class).hash(text);
		System.out.println(hash);
		
		String encrypted = Manager.of(Security.class).encrypt(text, key);
		//System.out.println(encrypted);
		
		byte[] decrypted = Manager.of(Security.class).decrypt(encrypted, key);
		//System.out.println(decrypted);
		
		String hash2 = Manager.of(Security.class).hash(decrypted);
		System.out.println(hash2);
		
		//System.out.println("DECRYPTED MATCH ? " + text.equals(decrypted));
		System.out.println("HASH MATCH ? " + hash.equals(hash2));
	}
	
	@SuppressWarnings("unused")
	public static void m10()
	{
		//String json = "{\"key\": \"value\", \"bool\": true, \"numeric\": 123.45, \"null\": null, \"array\": [1, 2, 3]}";
		String json = "// The standard test value.\r\n" + //30
				"{\r\n" + //33
				"	\"media\": {\r\n" + //46
				"		\"uri\": \"http://javaone.com/keynote.mpg\",\r\n" +//90 
				"		\"title\": \"Javaone Keynote\",\r\n" + 
				"		\"width\": 640,\r\n" + 
				"		\"height\": 480,\r\n" + 
				"		\"format\": \"video/mpg4\",\r\n" + 
				"		\"duration\": 18000000,    // half hour in milliseconds\r\n" + 
				"		\"size\": 58982400,        // bitrate * duration in seconds / 8 bits per byte\r\n" + 
				"		\"bitrate\": 262144,       // 256k\r\n" + 
				"		\"persons\": [\"Bill Gates\", \"Steve Jobs스\"],\r\n" + 
				"		\"player\": \"JAVA\",\r\n" + 
				"		\"copyright\": null\r\n" + 
				"	},\r\n" + 
				"	\"images\": [\r\n" + 
				"		{\r\n" + 
				"			\"uri\": \"http://javaone.com/keynote_large.jpg\",\r\n" + 
				"			\"title\": \"Javaone Keynote\",\r\n" + 
				"			\"width\": 1024,\r\n" + 
				"			\"height\": 768,\r\n" + 
				"			\"size\": \"LARGE\"\r\n" + 
				"		},\r\n" + 
				"		{\r\n" + 
				"			\"uri\": \"http://javaone.com/keynote_small.jpg\",\r\n" + 
				"			\"title\": \"Javaone Keynote\",\r\n" + 
				"			\"width\": 320,\r\n" + 
				"			\"height\": 240,\r\n" + 
				"			\"size\": \"SMALL\"\r\n" + 
				"		}\r\n" + 
				"	]\r\n" + 
				"}\r\n" + 
				"";
		long start = System.nanoTime();
		for( int i = 0; i < 1_000_000; i++ )
		{
			Data data = Json.decode(json);
		}
		long end = System.nanoTime();
		System.out.println("Json decode time " + (end-start));
	}
	
	public static void m9()
	{
		System.out.println("escape");
		System.out.println(Json.escape("Normal text 123!").equals("Normal text 123!"));
		System.out.println(Json.escape("Text with newline\n and tab\t characters.").equals("Text with newline\\n and tab\\t characters."));
		System.out.println(Json.escape("Café élan").equals("Caf\\u00e9 \\u00e9lan"));
		System.out.println(Json.escape("Emoji 👋 and some text").equals("Emoji \\ud83d\\udc4b and some text"));
		System.out.println(Json.escape("").equals(""));
		System.out.println(Json.escape("\u0000\u0001\u007F\u0080").equals("\\u0000\\u0001\\u007f\\u0080"));
		System.out.println(Json.escape("A mix of \ud83c\udf0d and regular text, and \u007F").equals("A mix of \\ud83c\\udf0d and regular text, and \\u007f"));
		
		System.out.println(Json.escape(new String(new byte[] { (byte) 0xE9 }, StandardCharsets.ISO_8859_1)).equals("\\u00e9"));
		System.out.println(Json.escape(new String(new byte[] { (byte) 0xC3, (byte) 0xA9 }, StandardCharsets.ISO_8859_1)).equals("\\u00e9"));
		
		System.out.println("unescape");
		System.out.println(Json.unescape("Normal text 123!").equals("Normal text 123!"));
		System.out.println(Json.unescape("Text with newline\\n and tab\\t characters.").equals("Text with newline\n and tab\t characters."));
		
		System.out.println(Json.unescape("Caf\\u00e9 \\u00e9lan").equals("Café élan"));
		System.out.println(Json.unescape("Emoji \\ud83d\\udc4b and some text").equals("Emoji 👋 and some text"));
		System.out.println(Json.unescape("").equals(""));
		System.out.println(Json.unescape("\\u0000\\u0001\\u007f\\u0080").equals("\u0000\u0001\u007F\u0080"));
		System.out.println(Json.unescape("A mix of \\ud83c\\udf0d and regular text, and \\u007f").equals("A mix of \\ud83c\\udf0d and regular text, and \u007F"));
		
		System.out.println(Json.unescape("\\u00e9").equals("é"));
		System.out.println(Json.unescape("\\u0kez").equals("\\u0kez"));
	}
	
	@SuppressWarnings("unused")
	public static void m8() throws Exception 
	{
		System.out.println("1.======== V1 V2");
		Manager.of(Executor.class).normal(() -> { return 42; })
		.or((e) -> { System.out.println("ERROR 1"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); })
		.await();
		
		System.out.println("2.======== E1 V1 V2");
		Manager.of(Executor.class).normal(() -> { if( true ) throw new RuntimeException("x"); return 42; })
		.or((e) -> { 
			System.out.println("ERROR 1"); return 0; 
		})
		.then((v) -> { System.out.println("VALUE 1 : " + v); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); })
		.await();
		
		System.out.println("3.======== E1 E2");
		Manager.of(Executor.class).normal(() -> { if( true ) throw new RuntimeException("x"); return 42; })
		.or((e) -> { System.out.println("ERROR 1"); if( true ) throw new RuntimeException("x"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); })
		.await();
		
		System.out.println("4.======== V1 E2");
		Manager.of(Executor.class).normal(() -> { return 42; })
		.or((e) -> { System.out.println("ERROR 1"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); if( true ) throw new RuntimeException("x"); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); })
		.await();
		
		System.out.println("5.======== V1 V2 E2");
		Manager.of(Executor.class).normal(() -> { return 42; })
		.or((e) -> { System.out.println("ERROR 1"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); if( true ) throw new RuntimeException("x"); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); })
		.await();
		
		System.out.println("6.======== V1 E2 CATCH");
		Manager.of(Executor.class).normal(() -> { return 42; })
		.or((e) -> { System.out.println("ERROR 1"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); if( true ) throw new RuntimeException("x"); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); if( true ) throw new RuntimeException("x"); })
		.or(() -> { System.out.println("CATCH"); })
		.await();

		System.out.println("7.======== V1 V2 E2 CATCH");
		Manager.of(Executor.class).normal(() -> { return 42; })
		.or((e) -> { System.out.println("ERROR 1"); return 0; })
		.then((v) -> { System.out.println("VALUE 1 : " + v); return ++v; })
		.then((v) -> { System.out.println("VALUE 2 : " + v); if( true ) throw new RuntimeException("x"); return ++v; })
		.or((e) -> { System.out.println("ERROR 2"); if( true ) throw new RuntimeException("x"); })
		.or(() -> { System.out.println("CATCH"); })
		.await();
	}
	
	@SuppressWarnings("unchecked")
	public static void m1() throws Exception
	{
		Item<?> i = (Item<?>) Registry.add(Factory.of(Dynamic.class).get(Dynamic.class).build(Data.map()
				.put("code", 
				"import aeonics.*;\nimport aeonics.data.*;\nimport aeonics.template.*;\nimport aeonics.entity.*;\nimport aeonics.Main.*;\n"
				+ "public class Serverless implements Item\n"
				+ "	{\n"
				+ "		public static final class Fish extends Animal\n"
				+ "		{\n"
				+ "			public String shout() {\n"
				+ "				return \"Bubble\";\n"
				+ "			}\n"
				+ "		}\n"
				+ "		\n"
				+ "		public Template<Animal> template() { return new Template<Animal>(Fish.class, Animal.class); }\n"
				+ "	};")
			)).compile();
		Factory.add(i.template());
		
		Entity e = Registry.add(Factory.build(Data.map().put("__category", "dynamic").put("__type", "dynamic")
				.put("code", 
				"import aeonics.*;\nimport aeonics.data.*;\nimport aeonics.template.*;\nimport aeonics.entity.*;\nimport aeonics.Main.*;\n"
				+ "public class Serverless implements Item\n"
				+ "	{\n"
				+ "		public static final class Lion extends Animal\n"
				+ "		{\n"
				+ "			public String shout() {\n"
				+ "				return \"Grrrrr\";\n"
				+ "			}\n"
				+ "		}\n"
				+ "		\n"
				+ "		public Template<Animal> template() { return new Template<Animal>(Lion.class, Animal.class); }\n"
				+ "	};")
			));
		Factory.add(((Dynamic.Type<Item<?>>)e).compile().template());
		
		Registry.of("Animal").put(Factory.of("Animal").get("Fish").build(Data.map()));
		Registry.of("Animal").put(Factory.of("Animal").get("Lion").build(Data.map()));
		
		/*for( Animal a : Registry.of(Animal.class) )
		{
			System.out.println(a.shout() + a.id());
		}
		for( Registry<?> r : Registry.all() )
		{
			System.out.println(r.category());
			for( Entity x : r )
				System.out.println("    >> " + x.valueOf("name"));
		}*/
	}
	
	public static void m7() throws Exception
	{	
		class Noop extends Action
		{
			class Type extends Action.Type
			{
				public Map<String, Message> accept(Message message, String input, Set<String> outputs)
				{
					Map<String, Message> m = new HashMap<>();
					for( String output : outputs ) m.put(output, message);
					return m;
				}
			}
			
			public Action.Template<Noop.Type> template()
			{
				return new Action.Template<Noop.Type>(Noop.Type.class, Noop.class)
					.creator(Noop.Type::new);
			}
			
			public Class<Noop.Type> entity() { return Noop.Type.class; }
		}
		
		Destination.Type destination = new Destination.Type()
		{
			{
				initialize("", "", null, false);
			}
			
			public void accept(Message message, String input)
			{
				try
				{
					Network.Connection c = message.connection();
					c.write("HTTP/1.1 200 OK\r\n"
							+ "Server: Test\r\n"
							+ "Content-Length: 12\r\n"
							+ "Connection: keep-alive\r\n"
							+ "Content-Type: text/html\r\n"
							+ "\r\n"
							+ "Hello world!");
				}
				catch(Exception e) { e.printStackTrace(); }
			}
		};
		
		Factory.add(new Topic());
		Factory.add(new Flow());
		Factory.add(new Queue());
		Factory.add(new Noop());
		
		Registry.of(Destination.class).put(destination);
		String action = Registry.of(Action.class).put(Factory.of(Action.class).get(Noop.class).build(Data.map()
				.put("destinations", Data.list().add(
					Data.map().put("id", destination.id()).put("input", "in").put("output", "out")
					)
				)
				)).id();
		String queue = Registry.of(Queue.class).put(Factory.of(Queue.class).get(Queue.class).build(Data.map().put("concurrency", "8")
				.put("actions", Data.list().add(Data.map().put("id", action).put("channel", "xx")))
				)).id();
		String topic = Registry.of(Topic.class).put(Factory.of(Topic.class).get(Topic.class).build(Data.map().put("name", "http").put("queues", Data.list()
				.add(Data.map().put("id", queue).put("binding", "#"))))).id();
		
		class Publisher extends Origin
		{
			class Type extends Origin.Type {
				public void stop() { }
				public void start() { }
			}
			public Origin.Template<Publisher.Type> template() { return new Origin.Template<>(Type.class, Publisher.class); }
		}
		Origin.Type origin = Registry.of(Origin.class).put(new Publisher().template().build(Data.map().put("topics", Data.list()
				.add(Data.map().put("id", topic).put("channel", "request"))
			)));
		
		Manager.of(Network.class).server("0.0.0.0", 80)
		.onAccept().then((c) -> 
		{
			c.onReady().then((c2) ->
			{
				for( byte[] b = c2.next(); b != null; b = c2.next() )
				{
					Message m = new Message("/api/ping");
					m.connection(c2);
					m.content(Data.map().put("content", b));
					
					origin.emit(m, "request");
				}
			});
		});
		System.out.println(">>> READY");
	}
	
	public static void m3()
	{
		Registry.add(new Scheduler.Cron.Type()
		{
			public void accept(ZonedDateTime t)
			{
				System.out.println("It is " + t);
			}

			public ZonedDateTime start()
			{
				return ZonedDateTime.now().minusWeeks(47);
			}

			public String rule()
			{
				return "RRULE:FREQ=SECONDLY;INTERVAL=3";
			}
		});
		
		Manager.of(Scheduler.class).in((t) -> { System.out.println("SCHEDULED IN " + t); }, 15_000);
	}
	
	public static void m4() throws Exception
	{
		//Manager.of(Config.class).set(Manager.class, Network.class, "timeout", "5000");
		
		Manager.of(Network.class).server("0.0.0.0", 80)
			.onAccept().then((c) -> 
			{
				System.out.println("ACCEPTED");
				
				c.onReady().then((c2) ->
				{
					for( byte[] b = c2.next(); b != null; b = c2.next() )
					{
						try
						{ 
							c2.write("HTTP/1.1 200 OK\r\n"
								+ "Server: Test\r\n"
								+ "Content-Length: 12\r\n"
								+ "Connection: keep-alive\r\n"
								+ "Content-Type: text/html\r\n"
								+ "\r\n"
								+ "Hello world!");
						} catch(Exception e) { e.printStackTrace(); }
					}
				});
			});
		System.out.println(">>> READY");
	}
	
	public static void m5() throws Exception
	{
		String key = new String(Files.readAllBytes(Path.of("D:\\Documents\\aeonics\\crt\\privkey.pem")));
		key = key.replaceAll("\r?\n", "").replaceFirst(".*?-+[A-Z ]+-+", "").replaceFirst("-+[A-Z ]+-+.*$", "");
		byte[] privkey = java.util.Base64.getDecoder().decode(key.getBytes());
		PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(privkey);
		CertificateFactory factory = CertificateFactory.getInstance("X.509");
		Object[] os = factory.generateCertificates(new ByteArrayInputStream(Files.readAllBytes(Path.of("D:\\Documents\\aeonics\\crt\\fullchain.pem")))).toArray();
		X509Certificate cert = (X509Certificate) os[0];
		KeyFactory kf = KeyFactory.getInstance(cert.getPublicKey().getAlgorithm());
		PrivateKey pk = kf.generatePrivate(spec);
		
		Manager.of(Network.class).server("0.0.0.0", 443, new SecurityOptions()
				.withServerCertificate(cert, pk))
		.onAccept().then((c) -> 
		{
			System.out.println("ACCEPTED");
			
			c.onReady().then((c2) ->
			{
				for( byte[] b = c2.next(); b != null; b = c2.next() )
				{
					try
					{ 
						c2.write("HTTP/1.1 200 OK\r\n"
							+ "Server: Test\r\n"
							+ "Content-Length: 12\r\n"
							+ "Connection: keep-alive\r\n"
							+ "Content-Type: text/html\r\n"
							+ "\r\n"
							+ "Hello world!");
					} catch(Exception e) { e.printStackTrace(); }
				}
			});
		});
	System.out.println(">>> READY");
	}
	
	public static void m6(String invert, BiPredicate<String, String> matcher) throws Exception
	{
		int i = 1;

		//1
		System.out.println(i++ + ". " + (matcher.test("",    invert+"") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"aaa") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"bbb") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"*#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"+#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"#*") ? "pass" : "fail"));
		
		//10
		System.out.println(i++ + ". " + (matcher.test("",    invert+"#+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"*#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"+#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"#*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"#+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"aa*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"aa+") ? "fail" : "pass"));
		
		//20
		System.out.println(i++ + ". " + (matcher.test("",    invert+"*aa") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"+aa") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"aa#") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("",    invert+"#aa") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"b*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"b+") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"*b") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"+b") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"b#") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"#b") ? "pass" : "fail"));

		//30
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"a+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"a*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("././. /. aaa ./././", invert+"a*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa", invert+"./ ./ ./ .a*. /./ ./ ./") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("././. /. aaa ./././", invert+"/// ...a*... ///") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test(null,  invert+"a") ? "fail <-- should never fail" : "pass <-- should always pass"));
		System.out.println(i++ + ". " + (matcher.test("a", null) ? "fail <-- should never fail" : "pass <-- should always pass"));
		System.out.println(i++ + ". " + (matcher.test(null, null) ? "fail <-- should never fail" : "pass <-- should always pass"));
		System.out.println(i++ + ". " + (matcher.test(null,  invert+"#") ? "fail <-- should never fail" : "pass <-- should always pass"));
		System.out.println(i++ + ". " + (matcher.test(null,  invert+"*") ? "fail <-- should never fail" : "pass <-- should always pass"));
		
		//40
		System.out.println(i++ + ". " + (matcher.test("aaa",   invert+"a") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a",     invert+"aaa") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a",     invert+"a*#+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a",     invert+"a#*+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a",     invert+"aa*#+") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a",     invert+"aa#*+") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("aaa",   invert+"a*#+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("aaa",   invert+"a#*+") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b.c", invert+"a.b/c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("ab/c",  invert+"a/b/c") ? "fail" : "pass"));
		
		//50
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/*/c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/b/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/*/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/*/c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/*/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"***/***/***") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/b/#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/b#") ? "pass" : "fail"));
		
		//60
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/bc") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"a//c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"a//*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"a/*/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"*/*/c") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"*/*/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a//c",  invert+"*/b/*") ? "fail" : "pass"));
		
		//70
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*//*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a//*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*//c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a//c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/bc") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"ab/c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a*b/c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/b*c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a*b*c") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"abc") ? "fail" : "pass"));
		
		//80
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*/d") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*ccc/d") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*ccc/*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*/*") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*/#") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"*/b/*xxx#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"a/b/c*/*/*") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("./././  ././", invert+"#") ? "pass" : "fail"));
		System.out.println(i++ + ". " + (matcher.test("a/b/c", invert+"/././ ./ /. /.") ? "fail" : "pass"));
		
		//90
		System.out.println(i++ + ". " + (matcher.test("aaa/bbb", invert+"ccc/ddd") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("aaa/bbb", invert+"ccc/dd") ? "fail" : "pass"));
		System.out.println(i++ + ". " + (matcher.test("a..b//c", invert+"a//b..c") ? "pass" : "fail"));
	}
	
	public static void m2() throws Exception
	{
		AtomicInteger i_o = new AtomicInteger(0);
		AtomicInteger i_a = new AtomicInteger(0);
		AtomicInteger i_d = new AtomicInteger(0);
		final int n = 1_000_000;
		AtomicLong end = new AtomicLong(0);
		
		class Noop extends Action
		{
			class Type extends Action.Type
			{
				public Map<String, Message> accept(Message message, String input, Set<String> outputs)
				{
					//int i = 
							i_a.incrementAndGet();
					//System.out.println("ACTION " + i);
					Map<String, Message> m = new HashMap<>();
					for( String output : outputs ) m.put(output, message);
					return m;
				}
			}
			
			public Action.Template<Noop.Type> template()
			{
				return new Action.Template<Noop.Type>(Noop.Type.class, Noop.class)
					.creator(Noop.Type::new);
			}
			
			public Class<Noop.Type> entity() { return Noop.Type.class; }
		}
		
		Factory.add(new Topic());
		Factory.add(new Queue());
		Factory.add(new Noop());
		
		String destination = Registry.of(Destination.class).put(new Destination.Type()
			{
				{
					initialize("", "", null, false);
				}
				
				public void accept(Message message, String input)
				{
					int i = i_d.incrementAndGet();
					//System.out.println("DESTINATION " + i);
					if( i == n ) end.set(System.nanoTime());
				}
			}).id();
		String action = Registry.of(Action.class).put(Factory.of(Action.class).get(Noop.class).build(Data.map()
				.put("destinations", Data.list().add(
					Data.map().put("id", destination).put("input", "in").put("output", "out")
					)
				)
				)).id();
		String queue = Registry.of(Queue.class).put(Factory.of(Queue.class).get(Queue.class).build(Data.map().put("concurrency", "8")
				.put("actions", Data.list().add(Data.map().put("id", action).put("channel", "xx")))
				)).id();
		String topic = Registry.of(Topic.class).put(Factory.of(Topic.class).get(Topic.class).build(Data.map().put("name", "test").put("queues", Data.list()
				.add(Data.map().put("id", queue).put("binding", "#"))))).id();
		
		class Publisher extends Origin
		{
			class Type extends Origin.Type {
				public void stop() { }
				public void start() { } 
			}
			public Origin.Template<Publisher.Type> template() { return new Origin.Template<>(Type.class, Publisher.class); }
		}
		Origin.Type origin = Registry.of(Origin.class).put(new Publisher().template().build(Data.map().put("topics", Data.list()
				.add(Data.map().put("id", topic).put("channel", "request"))
			)));
		
		System.out.println(">>> READY");
		long start = System.nanoTime();
		for( int i = 0; i < n; i++ )
		{
			Message m = new Message("key");
			m.content(Data.map().put("content", "foobar"));
			//int j = 
					i_o.incrementAndGet();
			//System.out.println("ORIGIN " + j);
			origin.emit(m, "out");
		}

		while( end.get() == 0 ) Thread.sleep(1000);
		System.out.println("<<< DONE");
		
		System.out.println("# TIME " + (end.get()-start) + " > " + ((end.get()-start)/n) + " per round > " + (1_000_000_000 / ((end.get()-start)/n)) + " per sec");
	}
}
