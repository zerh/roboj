package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import roboj.cli.AppleSigning.Team;

/** The way of an app to a real phone, with what Xcode and adb would answer. */
public final class PhoneTests {
    private PhoneTests() {}

    public interface Runner {
        void test(String name, Body body);
    }

    public interface Body {
        void run() throws Exception;
    }

    private static void eq(Object got, Object expected) {
        if (!java.util.Objects.equals(got, expected)) throw new AssertionError("expected " + expected + " but got " + got);
    }

    private static final String LIST = """
            { "info" : { "outcome" : "success", "size" : 1.5e3 }, "result" : { "devices" : [
              { "connectionProperties" : { "pairingState" : "paired", "transportType" : "localNetwork", "tunnelState" : "disconnected" },
                "deviceProperties" : { "developerModeStatus" : "enabled", "name" : "iPad", "osVersionNumber" : "26.1" },
                "hardwareProperties" : { "deviceType" : "iPad", "reality" : "physical", "udid" : "AAAA" }, "tags" : [ ], "nothing" : null },
              { "connectionProperties" : { "pairingState" : "paired", "tunnelState" : "unavailable" },
                "hardwareProperties" : { "deviceType" : "iPhone", "udid" : "AWAY" } },
              { "connectionProperties" : { "pairingState" : "paired", "tunnelState" : "connected" },
                "hardwareProperties" : { "deviceType" : "appleWatch", "udid" : "WATCH" } },
              { "connectionProperties" : { "pairingState" : "PAIR", "transportType" : "wired", "tunnelState" : "TUNNEL" },
                "deviceProperties" : { "developerModeStatus" : "MODE", "name" : "Ana\\u2019s \\"iPhone\\"", "osVersionNumber" : "18.5" },
                "hardwareProperties" : { "deviceType" : "iPhone", "reality" : "physical", "udid" : "00008020-0001" } }
            ] } }""";
    private static final String TEAMS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            <plist version="1.0"><dict><key>Other</key><data>AAAA</data><key>IDEProvisioningTeamByIdentifier</key><dict><key>1-2-3</key><array>
              <dict><key>isFreeProvisioningTeam</key><true/><key>teamID</key><string>FREE123456</string><key>teamName</key><string>Ana (Personal Team)</string></dict>
              TWO
            </array></dict></dict></plist>""";
    private static final String SECOND = "<dict><key>isFreeProvisioningTeam</key><false/><key>teamID</key><string>PAID123456</string><key>teamName</key><string>Company &amp; Co</string></dict>";
    private static final String CERTIFICATE = """
            -----BEGIN CERTIFICATE-----
            MIID4TCCAsmgAwIBAgIUbovMxbK0zyUVSjzr9XxtOPrY/kEwDQYJKoZIhvcNAQEL
            BQAwfzERMA8GCgmSJomT8ixkAQEMAVgxLDAqBgNVBAMMI0FwcGxlIERldmVsb3Bt
            ZW50OiBBbmEgKFpaWlpaWlpaWlopMRMwEQYDVQQLDApBQkNERTEyMzQ1MRowGAYD
            VQQKDBFBbmEgQ29tcGFueSwgSW5jLjELMAkGA1UEBhMCVVMwIBcNMjYxMjI1MDcz
            MDQ4WhgPMjEyNjEyMDEwNzMwNDhaMH8xETAPBgoJkiaJk/IsZAEBDAFYMSwwKgYD
            VQQDDCNBcHBsZSBEZXZlbG9wbWVudDogQW5hIChaWlpaWlpaWlpaKTETMBEGA1UE
            CwwKQUJDREUxMjM0NTEaMBgGA1UECgwRQW5hIENvbXBhbnksIEluYy4xCzAJBgNV
            BAYTAlVTMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAniu8pA91uxc2
            ciNOo1EP2roDsEANNv76d8FrjN1n61TjI5f07iqjP97BdjTYgXhEpicl91ql1Be5
            Ma2xpNzEoTnE88qVszaRi6fzPeGbreuuukys5OIvDYO6KDowJTiDCMMpuzus02KB
            i+ttuYEp4237ez3lfH869guIxhwezbk+Xnfw/n4G/RCj515MR+k3tUOc8BdkenLQ
            IwtTNn+rIqzQvJdMsmP/9UbPN/idqczi/9hsJFyk/jOU1vsI8eYGrTvUWl8fYNQx
            +YxkR8bh4RRZBZizaRAt+hQfEsqyJLO5qLpPtEsIvVnODBZ54baVqRxpGYgSL672
            9VYY6WDjrwIDAQABo1MwUTAdBgNVHQ4EFgQUZsZ4X0grbaOJuRQlMveTLoyoUbsw
            HwYDVR0jBBgwFoAUZsZ4X0grbaOJuRQlMveTLoyoUbswDwYDVR0TAQH/BAUwAwEB
            /zANBgkqhkiG9w0BAQsFAAOCAQEAZ9NA21uUfBLE3/94AtmSdomZdoLvpNzDdqZC
            nAROKbl0UzA8JWClaJhGSqZ46GO4l+kmjc6ZtTPFHj+izRtxOjtyE5Wn/OEQVvgA
            nKFr6L1gNPYqwrtZ9SGrkTyl/lmN+iED+gGct47K88dLQR35a/NtkMUk5QFDMXV5
            yjP2t9P81MLmgQP7nsbZiPOTxit8cDzLbxxmQvM29l0QQlyrrWP+kZ5HYYoI8TIJ
            /VSb1RcdlPz4KqMJHBh1FsAe1BlXH5GdeAcX+Ibw+0IqPdOVaZxNgWRdZjpY9RVs
            YdGqRwQv44O6tWp4qb2XASGUcFUf+FUpW1ddAbRsQ3ADsmZ8nQ==
            -----END CERTIFICATE-----
            """;

    /** A Mac where everything is ready, until a test changes it. */
    private static final class Mac implements Shell {
        final List<String> ran = new ArrayList<>();
        final Path ios = Files.createTempDirectory("roboj"), work = Files.createTempDirectory("roboj");
        String list = LIST.replace("PAIR", "paired").replace("TUNNEL", "connected").replace("MODE", "enabled"), old = "", teams = TEAMS.replace("TWO", ""), certificates = "";
        String simulators = """
                == Devices ==
                -- iOS 17.4 --
                    iPhone SE (3rd generation) (53C099FD-07CC-4993-81BB-76B08A45A778) (Shutdown)
                    iPhone 15 (C1340EE5-887D-406A-8EA3-0BF4F522EDFB) (Shutdown)
                    iPad Air (5th generation) (32E7DBEA-AE37-4DDE-B8BD-AA8DD361336E) (Shutdown)
                -- iOS 9.3 --
                    iPhone 6s (11111111-887D-406A-8EA3-0BF4F522EDFB) (Shutdown)
                -- watchOS 10.4 --
                    iPhone of a watch (22222222-887D-406A-8EA3-0BF4F522EDFB) (Booted)
                """;
        Result xcode = new Result(0, "Xcode 26.1"), signing = new Result(0, ""), launch = new Result(0, ""), opened = new Result(0, "");

        Mac() throws IOException {
            Files.writeString(ios.resolve("robovm.properties"), "app.id=com.ana.shop\napp.executable=Shop\n");
        }

        @Override
        public Result run(Path dir, Map<String, String> environment, boolean show, List<String> command) throws IOException {
            String line = String.join(" ", command);
            ran.add(line);
            if (line.endsWith("xcodebuild -version")) return xcode;
            if (line.contains("devicectl list")) {
                Files.writeString(Path.of(command.getLast()), list);
                return new Result(0, "");
            }
            if (line.contains("xctrace")) return new Result(0, old);
            if (line.startsWith("defaults")) return new Result(0, teams);
            if (line.startsWith("security find")) return new Result(0, certificates);
            if (line.startsWith("security cms")) return new Result(0, "note: something\n<?xml version=\"1.0\"?><plist version=\"1.0\"><dict><key>UUID</key><string>PROFILE-1</string></dict></plist>\n");
            if (line.contains("xcodebuild -project")) return signing;
            if (line.contains("launchIOSDevice") || line.contains("robovmInstall")) return launch;
            if (line.contains("simctl launch")) return opened;
            if (line.contains("simctl list")) return new Result(0, simulators);
            if (line.contains("simctl") || line.startsWith("cp ") || line.startsWith("open ")) return new Result(0, "");
            throw new AssertionError(line);
        }

        String go(String team) throws Exception {
            return says(() -> new IPhoneRunner(this, new AppleSigning(this, work)).run(ios, team));
        }

        String simulate() throws Exception {
            return says(() -> new SimulatorRunner(this).run(ios));
        }

        /** What the person reads if it cannot be done, or "installed". */
        private static String says(Body what) throws Exception {
            java.io.PrintStream before = System.out;
            System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
            try {
                what.run();
                return "installed";
            } catch (IOException e) {
                return e.getMessage().strip();
            } finally {
                System.setOut(before);
            }
        }

        boolean built() {
            return ran.stream().anyMatch(l -> l.contains("launchIOSDevice"));
        }
    }

    private static AppLinks links(String kinds) {
        Properties settings = new Properties();
        settings.setProperty("links", kinds);
        return new AppLinks(settings);
    }

    public static void all(Runner on) {
        on.test("links: both phones know which ones open the app, and forget those that are taken away", () -> {
            String fresh = Files.readString(Path.of("phones/android/app/src/main/AndroidManifest.xml")).replace("\r\n", "\n");
            String before = fresh.replaceAll("(?s)\n *<!-- roboj:links -->.*<!-- /roboj:links -->", "");
            eq(before.contains("roboj:links"), false);
            String now = links("irc, IRCS").inManifest(fresh);
            eq(links("irc, IRCS").inManifest(before), now);
            eq(links("irc,ircs").inManifest(now), now);
            eq(now.contains("<data android:scheme=\"irc\" />\n                <data android:scheme=\"ircs\" />"), true);
            eq(now.indexOf("scheme=\"irc\"") < now.indexOf("</activity>"), true);
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new java.io.ByteArrayInputStream(now.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            eq(links("").inManifest(now), fresh);
            eq(links("").inManifest(before), before);
            eq(links("irc").inPlist("com.ana.chat", "").contains("<key>CFBundleURLSchemes</key><array><string>irc</string></array>"), true);
            eq(links("").inPlist("com.ana.chat", ""), "");
            for (String wrong : List.of("shop://", "https", "7up")) {
                try {
                    links(wrong);
                } catch (Main.Stop e) {
                    continue;
                }
                throw new AssertionError(wrong);
            }
        });
        on.test("iphone: signs for the one with the cable, and installs it there", () -> {
            Mac m = new Mac();
            eq(m.go(null), "installed");
            String sign = m.ran.stream().filter(l -> l.contains("-project")).findFirst().orElseThrow();
            for (String x : List.of("-destination id=00008020-0001 ", "PRODUCT_BUNDLE_IDENTIFIER=com.ana.shop ", "DEVELOPMENT_TEAM=FREE123456 ", "-allowProvisioningUpdates ")) eq(sign.contains(x) ? x : sign, x);
            eq(m.ran.getLast().endsWith("-Probovm.device.udid=00008020-0001 -Probovm.iosProvisioningProfile=PROFILE-1"), true);
            eq(Files.exists(m.work.resolve("Signing.xcodeproj/project.pbxproj")), true);
        });
        on.test("iphone: reads the phones that Xcode sees, and forgets those that are away", () -> {
            List<IPhone> all = IPhone.read(LIST.replace("PAIR", "unpaired").replace("TUNNEL", "unavailable").replace("MODE", "disabled"));
            eq(all.stream().map(IPhone::name).toList(), List.of("iPad", "Ana\u2019s \"iPhone\""));
            eq(all.get(1).trusted() + " " + all.get(1).developer() + " " + all.get(1).version() + " " + all.get(1).cable(), "false false 18.5 true");
            eq(IPhone.readOld("""
                    == Devices ==
                    Ana's Mac (6B1C3B0E-0000-5555-8888-000000000000)
                    Ana's iPhone (16.7.1) (00008020-000123412341234E)
                    == Devices Offline ==
                    Other (17.0) (00008020-000123412341234F)
                    == Simulators ==
                    iPhone 16 (18.0) (6B1C3B0E-0000-5555-8888-000000000001)
                    """).toString(), "[IPhone[name=Ana's iPhone, udid=00008020-000123412341234E, version=16.7.1, cable=true, trusted=true, developer=true]]");
        });
        on.test("iphone: says what is missing before it builds", () -> {
            for (String[] x : new String[][] {{"PAIR", "unpaired", "tap \"Trust\""}, {"MODE", "disabled", "Developer Mode"}}) {
                Mac m = new Mac();
                m.list = LIST.replace(x[0], x[1]).replace("PAIR", "paired").replace("TUNNEL", "connected").replace("MODE", "enabled");
                eq(m.go(null).contains(x[2]), true);
                eq(m.built(), false);
            }
            Mac m = new Mac();
            m.list = "{\"result\":{\"devices\":[]}}";
            eq(m.go(null).startsWith("There is no iPhone."), true);
            m.xcode = new Shell.Result(1, "xcrun: error: unable to find utility \"xcodebuild\"");
            eq(m.go(null), "Install Xcode from the App Store and open it once. Then run this again.");
            m = new Mac();
            m.teams = "";
            eq(m.go(null).startsWith("Xcode does not have your Apple account"), true);
            eq(m.built(), false);
        });
        on.test("iphone: with several teams it asks, because it registers the app in that account", () -> {
            Mac m = new Mac();
            m.teams = TEAMS.replace("TWO", SECOND);
            String said = m.go(null);
            eq(said.contains("apple.team=FREE123456") && said.contains("FREE123456  Ana (Personal Team) (free)") && said.contains("PAID123456  Company & Co\n") | said.endsWith("PAID123456  Company & Co"), true);
            eq(m.go("PAID123456"), "installed");
            eq(m.ran.stream().anyMatch(l -> l.contains("DEVELOPMENT_TEAM=PAID123456")), true);
            eq(AppleSigning.certificates(CERTIFICATE), List.of(new Team("ABCDE12345", "Ana Company, Inc.", false)));
            m = new Mac();
            m.teams = "";
            m.certificates = CERTIFICATE;
            eq(m.go(null), "installed");
        });
        on.test("iphone: explains what Apple and the phone answer", () -> {
            Mac m = new Mac();
            m.signing = new Shell.Result(65, "/x/Signing.xcodeproj: error: Failed Registering Bundle Identifier: The app identifier \"com.ana.shop\" cannot be registered to your development team because it is not available. Change your bundle identifier");
            eq(m.go(null).startsWith("Someone else already uses the id com.ana.shop."), true);
            m.signing = new Shell.Result(65, "note: x\n/x: error: Something new\n** BUILD FAILED **");
            eq(m.go(null), "Xcode could not sign the app:\n\n/x: error: Something new");
            eq(m.built(), false);
            m = new Mac();
            m.launch = new Shell.Result(0, "ERROR: Unable to launch com.ana.shop because it has an invalid code signature, inadequate entitlements or its profile has not been explicitly trusted by the user.");
            eq(m.go(null).contains("VPN & Device Management > Ana (Personal Team) > Trust"), true);
        });
        on.test("ios: the simulator that is open or the newest one, without asking RoboVM for it", () -> {
            Mac m = new Mac();
            eq(m.simulate(), "installed");
            String app = m.ios.resolve("build/Shop.app").toString(), fifteen = "C1340EE5-887D-406A-8EA3-0BF4F522EDFB", se = "53C099FD-07CC-4993-81BB-76B08A45A778";
            eq(m.ran.stream().anyMatch(l -> l.contains("robovmInstall") && l.contains("-simulator ") && l.endsWith("-Probovm.iosSkipSigning=true")), true);
            eq(m.ran.contains("xcrun simctl boot " + fifteen), true);
            eq(m.ran.contains("xcrun simctl install " + fifteen + " " + app), true);
            eq(m.ran.getLast(), "xcrun simctl launch --console-pty --terminate-running-process " + fifteen + " com.ana.shop");
            m = new Mac();
            m.simulators = m.simulators.replace("76B08A45A778) (Shutdown)", "76B08A45A778) (Booted)");
            eq(m.simulate(), "installed");
            eq(m.ran.stream().anyMatch(l -> l.contains("simctl boot ")), false);
            eq(m.ran.getLast().endsWith(se + " com.ana.shop"), true);
        });
        on.test("ios: says what is missing before it builds, and stops if it fails", () -> {
            Mac m = new Mac();
            m.simulators = "== Devices ==\n-- iOS 17.4 --\n";
            eq(m.simulate().contains("xcodebuild -downloadPlatform iOS"), true);
            m.xcode = new Shell.Result(1, "Agreeing to the Xcode license requires admin privileges");
            eq(m.simulate().contains("sudo xcodebuild -license accept"), true);
            eq(m.ran.stream().anyMatch(l -> l.contains("robovmInstall")), false);
            m = new Mac();
            m.launch = new Shell.Result(1, "BUILD FAILED");
            eq(m.simulate().startsWith("Failed: " + String.join(" ", Main.gradleCommand("robovmInstall"))), true);
            eq(m.ran.stream().anyMatch(l -> l.contains("simctl install")), false);
            m = new Mac();
            m.opened = new Shell.Result(15, "hello");
            eq(m.simulate(), "installed");
            m.opened = new Shell.Result(1, "An error was encountered processing the command (domain=FBSOpenApplicationServiceErrorDomain, code=1)");
            eq(m.simulate(), "The simulator could not open the app.");
        });
        on.test("android: the phone goes before the emulator, and says why it cannot", () -> {
            String two = "List of devices attached\nemulator-5554\tdevice\nR58M\tdevice\n\n";
            eq(AndroidPhone.choose(AndroidPhone.read(two)).serial(), "R58M");
            eq(AndroidPhone.choose(AndroidPhone.read(two.replace("R58M\tdevice", "R58M\tunauthorized"))).serial(), "emulator-5554");
            for (String[] x : new String[][] {{"R58M\tunauthorized\n", "The phone is asking"}, {"R58M\toffline\n", "The phone is connected but"}, {"", "There is no phone."}}) {
                try {
                    AndroidPhone.choose(AndroidPhone.read("List of devices attached\n" + x[0]));
                    throw new AssertionError(x[1]);
                } catch (IOException e) {
                    eq(e.getMessage().startsWith(x[1]) ? x[1] : e.getMessage(), x[1]);
                }
            }
        });
    }
}
