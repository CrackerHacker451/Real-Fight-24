package com.realfight24;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class EmbeddedServer {
    private static ServerSocket serverSocket;
    private static int port = 3000;
    private static final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private static final Random random = new Random();
    private static final ScheduledExecutorService botScheduler = Executors.newScheduledThreadPool(1);
    private static boolean running = false;

    public static class Player {
        public int id;
        public String name;
        public int hp = 100;
        public int hits = 0;
        public String key;
        public long last;
        public long ready = 0;
        public long next = 0;
        public boolean isBot = false;
        public Task task;
    }

    public static class Task {
        public boolean reverse;
        public int[] seq;
        public long until;
    }

    public static class Room {
        public String code;
        public List<Player> players = new ArrayList<>();
        public String phase = "waiting";
        public String event = "Waiting for players";
        public String result;
        public int host;
        public long end;
        public long updated;
    }

    public static synchronized void start() {
        if (running) return;
        try {
            serverSocket = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
        } catch (Exception e) {
            try {
                port = 8080;
                serverSocket = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
            } catch (Exception ex) {
                return;
            }
        }
        running = true;

        new Thread(() -> {
            while (running && serverSocket != null && !serverSocket.isClosed()) {
                try {
                    Socket socket = serverSocket.accept();
                    new Thread(() -> handleSocket(socket)).start();
                } catch (Exception ignored) {
                }
            }
        }).start();

        botScheduler.scheduleAtFixedRate(EmbeddedServer::botTick, 1, 1, TimeUnit.SECONDS);
    }

    public static int getPort() {
        return port;
    }

    public static String getUrl() {
        return "http://127.0.0.1:" + port;
    }

    private static void handleSocket(Socket socket) {
        try {
            socket.setSoTimeout(5000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            OutputStream out = socket.getOutputStream();

            String line = reader.readLine();
            if (line == null) {
                socket.close();
                return;
            }

            int contentLength = 0;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase().startsWith("content-length:")) {
                    contentLength = Integer.parseInt(line.substring(15).trim());
                }
            }

            char[] bodyChars = new char[contentLength];
            int read = 0;
            while (read < contentLength) {
                int r = reader.read(bodyChars, read, contentLength - read);
                if (r <= 0) break;
                read += r;
            }

            String body = new String(bodyChars);
            JSONObject reqData = new JSONObject(body);
            JSONObject respData = play(reqData, System.currentTimeMillis());

            byte[] respBytes = respData.toString().getBytes(StandardCharsets.UTF_8);
            String headers = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: " + respBytes.length + "\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "Cache-Control: no-store\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.UTF_8));
            out.write(respBytes);
            out.flush();
        } catch (Exception e) {
            try {
                JSONObject err = new JSONObject().put("error", e.getMessage() != null ? e.getMessage() : "Server error");
                byte[] respBytes = err.toString().getBytes(StandardCharsets.UTF_8);
                String headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + respBytes.length + "\r\n\r\n";
                OutputStream out = socket.getOutputStream();
                out.write(headers.getBytes(StandardCharsets.UTF_8));
                out.write(respBytes);
                out.flush();
            } catch (Exception ignored) {
            }
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static synchronized void tickRoom(Room r, long now) {
        if ("done".equals(r.phase)) return;
        r.players.removeIf(p -> !p.isBot && (now - p.last > 45000 && "waiting".equals(r.phase)));
        for (Player p : r.players) {
            if (!p.isBot && now - p.last > 45000 && "live".equals(r.phase)) {
                p.hp = 0;
            }
        }

        List<Player> alive = new ArrayList<>();
        for (Player p : r.players) {
            if (p.hp > 0) alive.add(p);
        }

        boolean hostAlive = false;
        for (Player p : alive) {
            if (p.id == r.host) {
                hostAlive = true;
                break;
            }
        }
        if (!hostAlive) {
            r.host = alive.isEmpty() ? 0 : alive.get(0).id;
        }

        if (!"live".equals(r.phase)) return;

        if (alive.size() <= 1 || now >= r.end) {
            r.phase = "done";
            alive.sort((a, b) -> {
                int scoreA = a.hp * 1000 + a.hits;
                int scoreB = b.hp * 1000 + b.hits;
                return Integer.compare(scoreB, scoreA);
            });
            if (alive.isEmpty() || (alive.size() > 1 && (alive.get(0).hp * 1000 + alive.get(0).hits == alive.get(1).hp * 1000 + alive.get(1).hits))) {
                r.result = "Draw";
            } else {
                r.result = alive.get(0).name + " wins";
            }
        }
    }

    public static synchronized JSONObject play(JSONObject req, long now) throws Exception {
        String action = req.optString("action");
        String code = req.optString("code");
        String key = req.optString("key");
        String name = req.optString("name");

        Room r = rooms.get(code);
        Player p = null;

        if ("create".equals(action) || "join".equals(action)) {
            if (name == null || name.trim().isEmpty()) name = "Player";
            name = name.trim();
            if (!name.matches("^[A-Za-z0-9_-]{1,16}$")) {
                throw new Exception("Use 1–16 letters, digits, _ or -");
            }
            if ("create".equals(action)) {
                if (rooms.size() >= 500) throw new Exception("Server busy");
                do {
                    code = String.valueOf(100000 + random.nextInt(900000));
                } while (rooms.containsKey(code));
                r = new Room();
                r.code = code;
                rooms.put(code, r);
            }
            if (r == null) throw new Exception("Room not found");
            tickRoom(r, now);
            if (!"waiting".equals(r.phase) || r.players.size() >= 24) {
                throw new Exception("Room full or started");
            }
            for (Player q : r.players) {
                if (q.name.equalsIgnoreCase(name)) throw new Exception("Name taken");
            }
            int id;
            do {
                id = 1000 + random.nextInt(9000);
            } while (hasPlayerId(r, id));

            p = new Player();
            p.id = id;
            p.name = name;
            p.key = UUID.randomUUID().toString();
            p.last = now;
            r.players.add(p);
            if (r.host == 0) r.host = id;
        } else if ("add_bots".equals(action)) {
            if (r == null) throw new Exception("Room expired");
            tickRoom(r, now);
            p = findPlayerByKey(r, key);
            if (p == null) throw new Exception("Session expired");
            String[] botNames = {"Viper-Bot", "Ghost-Bot", "Shadow-Bot", "Rex-Bot"};
            for (String bName : botNames) {
                if (r.players.size() >= 24) break;
                boolean exists = false;
                for (Player q : r.players) {
                    if (q.name.equalsIgnoreCase(bName)) {
                        exists = true;
                        break;
                    }
                }
                if (exists) continue;
                int bId;
                do {
                    bId = 1000 + random.nextInt(9000);
                } while (hasPlayerId(r, bId));
                Player bot = new Player();
                bot.id = bId;
                bot.name = bName;
                bot.key = "bot-" + UUID.randomUUID();
                bot.last = now;
                bot.isBot = true;
                r.players.add(bot);
            }
            r.event = "AI Bot opponents added!";
        } else {
            if (r == null) throw new Exception("Room expired");
            tickRoom(r, now);
            p = findPlayerByKey(r, key);
            if (p == null) throw new Exception("Session expired");
            p.last = now;

            if ("leave".equals(action)) {
                p.hp = 0;
                if ("waiting".equals(r.phase)) r.players.remove(p);
            } else if ("start".equals(action)) {
                if (r.host != p.id || !"waiting".equals(r.phase) || r.players.size() < 2) {
                    throw new Exception("Host needs at least two players");
                }
                r.phase = "live";
                r.end = now + 300000;
                r.event = "Round started";
            } else if (!"poll".equals(action)) {
                if (p.hp <= 0 || !"live".equals(r.phase)) throw new Exception("Round inactive");
                if ("tag".equals(action)) {
                    if (now < p.ready) throw new Exception("Recharging");
                    p.ready = now + 2500;
                    int badgeId = req.optInt("badge");
                    Player q = findPlayerById(r, badgeId);
                    if (q == null || q.id == p.id || q.hp <= 0) throw new Exception("Badge unavailable");
                    int damage = (r.end - now <= 60000) ? 50 : 25;
                    q.hp = Math.max(0, q.hp - damage);
                    p.hits++;
                    r.event = p.name + (q.hp > 0 ? " tagged " : " eliminated ") + q.name;
                } else if ("task".equals(action)) {
                    if (now < p.next) throw new Exception("Mission cooling down");
                    if (p.hp >= 100) throw new Exception("Already at full health");
                    p.next = now + 30000;
                    Task t = new Task();
                    t.reverse = p.hp <= 50;
                    t.seq = new int[5];
                    for (int i = 0; i < 5; i++) t.seq[i] = random.nextInt(4);
                    t.until = now + 12000;
                    p.task = t;
                } else if ("solve".equals(action)) {
                    Task t = p.task;
                    p.task = null;
                    JSONArray ans = req.optJSONArray("answer");
                    boolean ok = t != null && now < t.until && ans != null && ans.length() == 5;
                    if (ok) {
                        int[] expected = t.reverse ? reverseSeq(t.seq) : t.seq;
                        for (int i = 0; i < 5; i++) {
                            if (ans.optInt(i) != expected[i]) {
                                ok = false;
                                break;
                            }
                        }
                    }
                    if (!ok) throw new Exception("Mission failed");
                    p.hp = Math.min(100, p.hp + 25);
                    r.event = p.name + " recovered health";
                } else {
                    throw new Exception("Unknown action");
                }
            }
        }

        r.updated = now;
        tickRoom(r, now);

        JSONObject res = new JSONObject();
        res.put("code", r.code);
        res.put("key", p != null ? p.key : "");
        res.put("badge", p != null ? p.id : 0);
        res.put("host", p != null && r.host == p.id);
        res.put("phase", r.phase);
        res.put("event", r.event);
        if (r.result != null) res.put("result", r.result);
        res.put("left", Math.max(0, r.end - now));
        res.put("cool", p != null ? Math.max(0, p.ready - now) : 0);
        res.put("next", p != null ? Math.max(0, p.next - now) : 0);
        res.put("reverse", p != null && p.task != null && p.task.reverse);
        if (p != null && p.task != null && p.task.until > now) {
            JSONArray seqArr = new JSONArray();
            for (int sVal : p.task.seq) seqArr.put(sVal);
            res.put("task", seqArr);
        }
        JSONArray plArr = new JSONArray();
        for (Player q : r.players) {
            JSONObject plObj = new JSONObject();
            plObj.put("name", q.name);
            plObj.put("hp", q.hp);
            plObj.put("hits", q.hits);
            plObj.put("badge", q.id);
            plArr.put(plObj);
        }
        res.put("players", plArr);
        res.put("me", p != null ? p.name : "");
        return res;
    }

    private static boolean hasPlayerId(Room r, int id) {
        for (Player q : r.players) if (q.id == id) return true;
        return false;
    }

    private static Player findPlayerByKey(Room r, String key) {
        if (key == null) return null;
        for (Player q : r.players) if (key.equals(q.key)) return q;
        return null;
    }

    private static Player findPlayerById(Room r, int id) {
        for (Player q : r.players) if (q.id == id) return q;
        return null;
    }

    private static int[] reverseSeq(int[] seq) {
        int[] r = new int[seq.length];
        for (int i = 0; i < seq.length; i++) r[i] = seq[seq.length - 1 - i];
        return r;
    }

    private static void botTick() {
        long now = System.currentTimeMillis();
        for (Room r : rooms.values()) {
            if (!"live".equals(r.phase)) continue;
            synchronized (EmbeddedServer.class) {
                tickRoom(r, now);
                List<Player> livingBots = new ArrayList<>();
                List<Player> livingHumans = new ArrayList<>();
                List<Player> allLiving = new ArrayList<>();
                for (Player p : r.players) {
                    if (p.hp > 0) {
                        allLiving.add(p);
                        if (p.isBot) livingBots.add(p);
                        else livingHumans.add(p);
                    }
                }
                for (Player bot : livingBots) {
                    bot.last = now;
                    if (bot.hp < 100 && now >= bot.next && bot.task == null) {
                        bot.next = now + 30000;
                        bot.hp = Math.min(100, bot.hp + 25);
                        r.event = bot.name + " recovered health";
                    }
                    if (now >= bot.ready && allLiving.size() > 1) {
                        List<Player> targets = new ArrayList<>(allLiving);
                        targets.remove(bot);
                        if (!targets.isEmpty()) {
                            Player target = targets.get(random.nextInt(targets.size()));
                            bot.ready = now + 4000;
                            int damage = (r.end - now <= 60000) ? 50 : 25;
                            target.hp = Math.max(0, target.hp - damage);
                            bot.hits++;
                            r.event = bot.name + (target.hp > 0 ? " tagged " : " eliminated ") + target.name;
                        }
                    }
                }
            }
        }
    }
}
