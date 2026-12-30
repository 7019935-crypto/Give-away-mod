package gw;

import net.minecraft.client.Minecraft;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

/** Read-only, anonymous Twitch chat reader. No password or token needed. */
public class TwitchChat {
    private static final Pattern JOIN = Pattern.compile(
        ":(\\w+)!\\S+ PRIVMSG #\\w+ :!join\\s+(\\.?\\w{3,16})(?:\\s.*)?", Pattern.CASE_INSENSITIVE);
    private volatile Socket socket;
    volatile String status = "Not connected";

    void connect(String channel) {
        close();
        String ch = channel.trim().toLowerCase().replace("#", "");
        if (!ch.matches("\\w+")) { status = "Enter your channel name"; return; }
        status = "Connecting...";
        Thread t = new Thread(() -> {
            try (Socket s = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697)) {
                socket = s;
                var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                var out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                send(out, "NICK justinfan" + (10000 + (int) (Math.random() * 80000)));
                send(out, "JOIN #" + ch);
                String line;
                while ((line = in.readLine()) != null && socket == s) {
                    if (line.startsWith("PING")) send(out, "PONG :tmi.twitch.tv");
                    else if (line.contains(" 366 ")) status = "Connected to #" + ch;
                    else {
                        Matcher m = JOIN.matcher(line);
                        if (m.matches()) {
                            String user = m.group(1), name = m.group(2);
                            Minecraft.getInstance().execute(() -> Mod.join(user, name));
                        }
                    }
                }
                if (socket == s) status = "Disconnected, press Connect";
            } catch (IOException e) {
                status = "Connection lost, press Connect";
            }
        }, "twitch-chat");
        t.setDaemon(true);
        t.start();
    }

    private static void send(PrintWriter out, String s) { out.print(s + "\r\n"); out.flush(); }

    void close() {
        Socket s = socket;
        socket = null;
        if (s != null) try { s.close(); } catch (IOException ignored) {}
    }
}
