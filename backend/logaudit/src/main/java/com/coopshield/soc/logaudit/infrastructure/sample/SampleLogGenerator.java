package com.coopshield.soc.logaudit.infrastructure.sample;

import com.coopshield.soc.logaudit.application.LogSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Gera um conjunto de logs SINTETICO e deterministico (mesma data + mesma
 * semente = mesmos logs) de uma cooperativa financeira ficticia: um dia de
 * trabalho normal e, na madrugada, uma intrusao encadeada de ponta a ponta -
 * da varredura de portas a exfiltracao e limpeza de logs. Serve de
 * demonstracao e de teste de regressao dos detectores.
 *
 * <p>Todos os enderecos sao privados (RFC 1918) ou de documentacao (RFC 5737);
 * todos os MACs sao "localmente administrados" (prefixo 02:), portanto nao
 * pertencem a nenhum fabricante ou pessoa real.
 */
public final class SampleLogGenerator {

    public static final LocalDate DEFAULT_DATE = LocalDate.of(2026, 12, 10);
    public static final String ATTACKER_IP = "203.0.113.66";
    public static final String ROGUE_MAC = "02:99:00:00:0b:ad";
    public static final String ATTACKER_VPN_MAC = "02:77:aa:00:66:01";
    public static final String VPN_CLIENT_IP = "10.10.200.14";
    public static final String COMPROMISED_USER = "fernanda.lima";
    public static final String TRAVEL_USER = "roberto.nogueira";

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final String FW_EDGE_MAC = "02:1a:2b:01:00:01";
    private static final String FW_CORE_MAC = "02:1a:2b:01:00:02";
    private static final String ISP_ROUTER_MAC = "02:00:5e:00:00:01";
    private static final String VPN_INSIDE_MAC = "02:1a:2b:32:00:05";

    private record Asset(String id, String host, String ip, int vlan, String owner, int criticality) {
        String mac() {
            String[] o = ip.split("\\.");
            return String.format("02:1a:2b:%02x:00:%02x", vlan, Integer.parseInt(o[3]));
        }
    }

    private record User(String name, String id, Asset workstation, boolean remote, String remoteIp) {
    }

    private record Line(ZonedDateTime at, String text) {
    }

    private final LocalDate date;
    private final Random random;
    private final List<Asset> assets = new ArrayList<>();
    private final List<User> users = new ArrayList<>();
    private final List<Line> firewall = new ArrayList<>();
    private final List<Line> dhcp = new ArrayList<>();
    private final List<Line> auth = new ArrayList<>();
    private final List<Line> netflow = new ArrayList<>();

    public SampleLogGenerator(LocalDate date, long seed) {
        this.date = date;
        this.random = new Random(seed);
    }

    public static List<LogSource> generate(LocalDate date) {
        return new SampleLogGenerator(date, 20261210L).build();
    }

    public List<LogSource> build() {
        buildInventory();
        normalDay();
        attackNight();
        return List.of(
                new LogSource("firewall.log", render(firewall)),
                new LogSource("dhcp.log", render(dhcp)),
                new LogSource("auth.jsonl", render(auth)),
                new LogSource("netflow.jsonl", render(netflow)),
                new LogSource("asset-inventory.csv", inventoryCsv()));
    }

    // ------------------------------------------------------------------ inventario

    private Asset server(String host, String ip, int vlan, String owner, int criticality) {
        Asset a = new Asset("AST-" + String.format("%03d", assets.size() + 1), host, ip, vlan, owner, criticality);
        assets.add(a);
        return a;
    }

    private void buildInventory() {
        server("DC-01", "10.10.10.10", 10, "Infraestrutura", 5);
        server("FS-FIN-01", "10.10.10.20", 10, "Financeiro", 5);
        server("APP-CORE-01", "10.10.10.30", 10, "Sistemas", 5);
        server("DB-CORE-01", "10.10.10.40", 10, "Sistemas", 5);
        server("BKP-01", "10.10.10.50", 10, "Infraestrutura", 4);
        server("VPN-GW-01", "172.16.50.5", 50, "Infraestrutura", 4);
        server("WEB-01", "172.16.50.10", 50, "Canais Digitais", 3);
        server("JUMP-RDP-01", "172.16.50.20", 50, "Infraestrutura", 4);
        String[] atendimento = {"fernanda.lima", "joao.pereira", "aline.rocha", "bruno.alves", "camila.ribeiro",
                "diego.martins", "elisa.carvalho", "felipe.araujo", "gabriela.mendes", "henrique.barros",
                "isabela.freitas", "lucas.teixeira"};
        String[] financeiro = {"roberto.nogueira", "juliana.castro", "marcos.vieira", "natalia.moura",
                "otavio.ramos", "paula.correia", "rafael.dias", "sabrina.lopes"};
        String[] ti = {"marina.souza", "carlos.eduardo", "ana.beatriz", "patricia.gomes"};
        addUsers(atendimento, "WS-ATD", 20, "Atendimento", 2);
        addUsers(financeiro, "WS-FIN", 30, "Financeiro", 3);
        addUsers(ti, "WS-TI", 40, "Tecnologia", 3);
    }

    private void addUsers(String[] names, String prefix, int vlan, String owner, int criticality) {
        for (int i = 0; i < names.length; i++) {
            Asset ws = server(String.format("%s-%03d", prefix, i + 1), "10.10." + vlan + "." + (11 + i), vlan, owner,
                    criticality);
            boolean remote = names[i].equals("juliana.castro") || names[i].equals("paula.correia");
            users.add(new User(names[i], String.format("u-%04d", 1001 + users.size()), ws, remote,
                    remote ? "198.51.100." + (21 + users.size() % 5) : null));
        }
    }

    private Asset asset(String host) {
        return assets.stream().filter(a -> a.host().equals(host)).findFirst().orElseThrow();
    }

    private User user(String name) {
        return users.stream().filter(u -> u.name().equals(name)).findFirst().orElseThrow();
    }

    private String inventoryCsv() {
        StringBuilder sb = new StringBuilder("# Exportacao sintetica da CMDB - cooperativa ficticia\n");
        sb.append("asset_id,hostname,mac,ip,vlan,owner,criticality\n");
        for (Asset a : assets) {
            String mac = a.host().equals("VPN-GW-01") ? VPN_INSIDE_MAC : a.mac();
            sb.append(String.join(",", a.id(), a.host(), mac, a.ip(), String.valueOf(a.vlan()), a.owner(),
                    String.valueOf(a.criticality()))).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ dia normal

    private void normalDay() {
        for (User u : users) {
            ZonedDateTime arrival = at(7, 45).plusSeconds(random.nextInt(90 * 60));
            if (u.remote()) {
                vpnLogin(arrival, u, u.remoteIp(), false, null, "NB-" + u.workstation().host().substring(3), 0);
                fwCore(arrival.plusMinutes(3), "ACCEPT", "10.10.200." + (21 + users.indexOf(u) % 5), VPN_INSIDE_MAC,
                        200, "10.10.10.30", 443);
            } else {
                Asset ws = u.workstation();
                dhcp.add(new Line(arrival.minusMinutes(2), dhcpLine(arrival.minusMinutes(2), "DHCPDISCOVER from "
                        + ws.mac() + " (" + ws.host() + ") via eth1." + ws.vlan())));
                dhcp.add(new Line(arrival.minusMinutes(2).plusSeconds(1), dhcpLine(arrival.minusMinutes(2)
                        .plusSeconds(1), "DHCPACK on " + ws.ip() + " to " + ws.mac() + " (" + ws.host() + ") via eth1."
                        + ws.vlan())));
                if (random.nextInt(10) == 0) {
                    adLogin(arrival.minusSeconds(40), u, false);
                }
                adLogin(arrival, u, true);
                if (ws.vlan() == 30) {
                    fwCore(arrival.plusMinutes(5), "ACCEPT", ws.ip(), ws.mac(), 30, "10.10.10.20", 445);
                }
                fwCore(arrival.plusMinutes(7), "ACCEPT", ws.ip(), ws.mac(), ws.vlan(), "10.10.10.30", 443);
            }
            String srcIp = u.remote() ? "10.10.200." + (21 + users.indexOf(u) % 5) : u.workstation().ip();
            int flows = 3 + random.nextInt(4);
            for (int f = 0; f < flows; f++) {
                ZonedDateTime t = arrival.plusMinutes(20 + random.nextInt(8 * 60));
                flow(t, srcIp, "198.51.100." + (10 + random.nextInt(50)), 443, 40_000L + random.nextInt(20_000_000),
                        u.workstation().vlan());
                if (f < 2) {
                    fwEdge(t, "ACCEPT", u.remote() ? "eth1.200" : "eth1." + u.workstation().vlan(), "eth0",
                            u.remote() ? VPN_INSIDE_MAC : u.workstation().mac(), srcIp,
                            "198.51.100." + (10 + random.nextInt(50)), 443, "SYN");
                }
            }
            ZonedDateTime leave = at(17, 0).plusSeconds(random.nextInt(90 * 60));
            authJson(leave, "authentication", "user-logout", "success", u.remote() ? "vpn-gw-01" : "dc-01",
                    u, u.remote() ? u.remoteIp() : u.workstation().ip(), null, null, null, null);
        }
        // Janela de manutencao legitima (falso positivo documentado de acesso fora do horario).
        User marina = user("marina.souza");
        adLogin(at(22, 10), marina, true);
        for (String server : List.of("10.10.10.10", "10.10.10.30", "10.10.10.40")) {
            fwCore(at(22, 12), "ACCEPT", marina.workstation().ip(), marina.workstation().mac(), 40, server, 3389);
        }
        // Publicacao legitima do site institucional.
        for (int i = 0; i < 20; i++) {
            fwEdge(at(9, 0).plusMinutes(random.nextInt(9 * 60)), "ACCEPT", "eth0", "eth1.50", ISP_ROUTER_MAC,
                    "198.51.100." + (130 + random.nextInt(100)), "172.16.50.10", 443, "SYN");
        }
        // Ruido de internet: tentativas esparsas bloqueadas (abaixo do limite de varredura).
        int[] noisePorts = {22, 23, 445, 3389, 8080, 1433};
        for (int i = 0; i < 25; i++) {
            fwEdge(at(0, 0).plusMinutes(random.nextInt(24 * 60 - 1)), "DROP", "eth0", "eth1.50", ISP_ROUTER_MAC,
                    "192.0.2." + (100 + i), "172.16.50." + (random.nextBoolean() ? 10 : 20),
                    noisePorts[random.nextInt(noisePorts.length)], "SYN");
        }
    }

    // ------------------------------------------------------------------ noite do ataque

    private void attackNight() {
        Asset rogueVlan99 = new Asset("-", "DESKTOP-7Q2K9LM", "10.10.99.23", 99, "-", 0);
        dhcp.add(new Line(at(1, 52), dhcpLine(at(1, 52), "DHCPDISCOVER from " + ROGUE_MAC
                + " (DESKTOP-7Q2K9LM) via eth1.99")));
        dhcp.add(new Line(at(1, 52).plusSeconds(1), dhcpLine(at(1, 52).plusSeconds(1), "DHCPACK on "
                + rogueVlan99.ip() + " to " + ROGUE_MAC + " (DESKTOP-7Q2K9LM) via eth1.99")));
        // 1) Dispositivo plantado na rede de convidados alcanca servidores (falha de segregacao).
        fwCore(at(1, 58), "ACCEPT", rogueVlan99.ip(), ROGUE_MAC, 99, "10.10.10.20", 445);
        fwCore(at(1, 58).plusSeconds(20), "ACCEPT", rogueVlan99.ip(), ROGUE_MAC, 99, "10.10.10.20", 445);
        fwCore(at(1, 59), "ACCEPT", rogueVlan99.ip(), ROGUE_MAC, 99, "10.10.10.10", 445);
        fwCore(at(2, 0), "DROP", rogueVlan99.ip(), ROGUE_MAC, 99, "10.10.10.40", 1433);

        // 2) Reconhecimento: varredura de portas a partir da internet.
        int[] ports = {21, 22, 23, 25, 53, 80, 110, 143, 443, 445, 1433, 3306, 3389, 5900, 8080, 8443};
        ZonedDateTime scan = at(2, 10);
        for (int i = 0; i < ports.length; i++) {
            String dst = i % 2 == 0 ? "172.16.50.20" : "172.16.50.10";
            boolean open = (ports[i] == 3389 && dst.equals("172.16.50.20")) || (ports[i] == 443
                    && dst.equals("172.16.50.10"));
            fwEdge(scan.plusSeconds(i * 7L), open ? "ACCEPT" : "DROP", "eth0", "eth1.50", ISP_ROUTER_MAC,
                    ATTACKER_IP, dst, ports[i], "SYN");
        }
        fwEdge(scan.plusSeconds(120), "ACCEPT", "eth0", "eth1.50", ISP_ROUTER_MAC, ATTACKER_IP, "172.16.50.20",
                3389, "SYN");
        // 3) RDP exposto a internet sendo usado.
        for (int i = 0; i < 4; i++) {
            fwEdge(at(2, 13).plusSeconds(i * 45L), "ACCEPT", "eth0", "eth1.50", ISP_ROUTER_MAC, ATTACKER_IP,
                    "172.16.50.20", 3389, "SYN");
        }
        // Linhas truncadas pelo coletor (qualidade de log).
        firewall.add(new Line(at(2, 14), TS.format(at(2, 14)) + " fw-edge-01 kernel: [FW-DROP] IN=eth0 OUT=eth1.50 "
                + "MAC=" + FW_EDGE_MAC + ":" + ISP_ROUTER_MAC + ":08:00 SRC=" + ATTACKER_IP + " DST=172.16.5"));
        firewall.add(new Line(at(2, 14).plusSeconds(1), TS.format(at(2, 14).plusSeconds(1))
                + " fw-edge-01 kernel: [FW-DROP] IN=eth0 OUT="));

        // 4) Password spraying contra a VPN.
        String[] sprayed = {"joao.pereira", "aline.rocha", "bruno.alves", "camila.ribeiro", "diego.martins",
                "elisa.carvalho", "marcos.vieira", "natalia.moura", "otavio.ramos", "rafael.dias"};
        for (int i = 0; i < sprayed.length; i++) {
            vpnLogin(at(2, 20).plusSeconds(i * 37L), user(sprayed[i]), ATTACKER_IP, true, ATTACKER_VPN_MAC,
                    "DESKTOP-K3V9QX", 0);
        }
        // 5) Forca bruta na conta da atendente, seguida de sucesso.
        User victim = user(COMPROMISED_USER);
        for (int i = 0; i < 14; i++) {
            vpnLogin(at(2, 27).plusSeconds(i * 17L), victim, ATTACKER_IP, true, ATTACKER_VPN_MAC, "DESKTOP-K3V9QX",
                    0);
        }
        vpnLogin(at(2, 31).plusSeconds(40), victim, ATTACKER_IP, false, ATTACKER_VPN_MAC, "DESKTOP-K3V9QX", 14);

        // 6) Movimentacao lateral via SMB a partir do cliente VPN.
        String[] targets = {"10.10.10.10", "10.10.10.20", "10.10.10.30", "10.10.10.40", "10.10.10.50",
                "10.10.30.11", "10.10.30.12"};
        for (int i = 0; i < targets.length; i++) {
            fwCore(at(2, 38).plusSeconds(i * 50L), targets[i].startsWith("10.10.10.") ? "ACCEPT" : "DROP",
                    VPN_CLIENT_IP, VPN_INSIDE_MAC, 200, targets[i], 445);
        }
        fwCore(at(2, 47), "ACCEPT", VPN_CLIENT_IP, VPN_INSIDE_MAC, 200, "10.10.10.10", 3389);

        // 7) Conta de servico usada interativamente e escalonamento de privilegio.
        User svc = new User("svc-backup", "u-9001", asset("BKP-01"), false, null);
        authJson(at(2, 52), "authentication", "user-login", "success", "dc-01", svc, VPN_CLIENT_IP, null, null,
                "Logon RemoteInteractive (tipo 10) de conta de servico", null);
        authJson(at(2, 55), "identity", "privilege-grant", "success", "dc-01", svc, VPN_CLIENT_IP, null, null,
                "Usuario adicionado ao grupo 'Domain Admins' (EventID 4728)", COMPROMISED_USER);

        // 8) Dispositivo plantado passa a responder pelo IP de uma estacao do financeiro (ARP spoofing).
        Asset finWs = asset("WS-FIN-005");
        for (int i = 0; i < 3; i++) {
            fwCore(at(3, 5).plusSeconds(i * 30L), i == 0 ? "DROP" : "ACCEPT", finWs.ip(), ROGUE_MAC, 30,
                    "10.10.10.20", 445);
        }

        // 9) Exfiltracao do servidor de arquivos financeiro.
        for (int i = 0; i < 12; i++) {
            flow(at(3, 12).plusMinutes(i * 2L + 1), "10.10.10.20", ATTACKER_IP, 443,
                    190_000_000L + random.nextInt(30_000_000), 10);
        }

        // 10) Limpeza da trilha de auditoria.
        authJson(at(3, 50), "identity", "audit-log-cleared", "success", "dc-01", svc, VPN_CLIENT_IP, null, null,
                "O log de auditoria Security foi limpo (EventID 1102)", null);

        // 11) Viagem impossivel: login na sede pela manha e, minutos depois, VPN a partir de Lisboa.
        User roberto = user(TRAVEL_USER);
        vpnLogin(at(9, 40).plusSeconds(1), roberto, "192.0.2.44", false, "02:55:10:00:00:44", "NB-ROB-PESSOAL", 0);
    }

    // ------------------------------------------------------------------ construtores de linha

    private ZonedDateTime at(int hour, int minute) {
        return ZonedDateTime.of(date, LocalTime.of(hour, minute), ZONE);
    }

    private String dhcpLine(ZonedDateTime t, String message) {
        return TS.format(t) + " dhcp-01 dhcpd[812]: " + message;
    }

    private void fwEdge(ZonedDateTime t, String verdict, String in, String out, String srcMac, String src, String dst,
                        int dport, String flags) {
        firewall.add(new Line(t, fwLine(t, "fw-edge-01", verdict, in, out, FW_EDGE_MAC, srcMac, src, dst, dport, flags)));
    }

    private void fwCore(ZonedDateTime t, String verdict, String src, String srcMac, int inVlan, String dst, int dport) {
        int outVlan = dst.startsWith("10.10.10.") ? 10 : Integer.parseInt(dst.split("\\.")[2]);
        firewall.add(new Line(t, fwLine(t, "fw-core-01", verdict, "eth1." + inVlan, "eth1." + outVlan, FW_CORE_MAC,
                srcMac, src, dst, dport, "SYN")));
    }

    private String fwLine(ZonedDateTime t, String host, String verdict, String in, String out, String dstMac,
                          String srcMac, String src, String dst, int dport, String flags) {
        return String.format(Locale.ROOT, "%s %s kernel: [FW-%s] IN=%s OUT=%s MAC=%s:%s:08:00 SRC=%s DST=%s LEN=60 "
                        + "TOS=0x00 PREC=0x00 TTL=%d ID=%d DF PROTO=TCP SPT=%d DPT=%d WINDOW=64240 RES=0x00 %s URGP=0",
                TS.format(t), host, verdict, in, out, dstMac, srcMac, src, dst, 48 + random.nextInt(80),
                random.nextInt(65535), 32768 + random.nextInt(28000), dport, flags);
    }

    private void adLogin(ZonedDateTime t, User u, boolean success) {
        authJson(t, "authentication", "user-login", success ? "success" : "failure", "dc-01", u,
                u.workstation().ip(), u.workstation().mac(), u.workstation().host(),
                success ? "Logon interativo (EventID 4624)" : "Falha de logon: senha incorreta (EventID 4625)", null);
    }

    private void vpnLogin(ZonedDateTime t, User u, String ip, boolean failure, String mac, String host,
                          int priorFailures) {
        authJson(t, "vpn", "user-login", failure ? "failure" : "success", "vpn-gw-01", u, ip, mac, host,
                failure ? "Falha de autenticacao na VPN SSL" : "Sessao VPN estabelecida"
                        + (priorFailures > 0 ? " apos " + priorFailures + " falhas" : ""), null);
    }

    private void authJson(ZonedDateTime t, String module, String action, String outcome, String observer, User u,
                          String ip, String mac, String host, String message, String target) {
        StringBuilder sb = new StringBuilder("{");
        field(sb, "@timestamp", TS.format(t));
        field(sb, "event.module", module);
        field(sb, "event.action", action);
        field(sb, "event.outcome", outcome);
        field(sb, "observer.hostname", observer);
        field(sb, "user.name", u.name());
        field(sb, "user.id", u.id());
        if (target != null) {
            field(sb, "user.target.name", target);
        }
        field(sb, "source.ip", ip);
        numberField(sb, "source.port", 40000 + random.nextInt(25000));
        if (mac != null) {
            field(sb, "source.mac", mac);
        }
        if (host != null) {
            field(sb, "host.name", host);
        }
        if ("vpn".equals(module)) {
            field(sb, "destination.ip", "172.16.50.5");
            numberField(sb, "destination.port", 443);
            field(sb, "network.transport", "tcp");
            field(sb, "session.id", String.format("vpn-%08x", random.nextInt()));
        }
        if (message != null) {
            field(sb, "message", message);
        }
        sb.setLength(sb.length() - 1);
        sb.append('}');
        auth.add(new Line(t, sb.toString()));
    }

    private void flow(ZonedDateTime t, String src, String dst, int dport, long bytes, int vlan) {
        StringBuilder sb = new StringBuilder("{");
        field(sb, "@timestamp", TS.format(t));
        field(sb, "event.module", "netflow");
        field(sb, "event.action", "network-flow");
        field(sb, "event.outcome", "success");
        field(sb, "observer.hostname", "fw-edge-01");
        field(sb, "source.ip", src);
        numberField(sb, "source.port", 32768 + random.nextInt(28000));
        field(sb, "destination.ip", dst);
        numberField(sb, "destination.port", dport);
        field(sb, "network.transport", "tcp");
        numberField(sb, "network.vlan.id", vlan);
        numberField(sb, "source.bytes", bytes);
        sb.setLength(sb.length() - 1);
        sb.append('}');
        netflow.add(new Line(t, sb.toString()));
    }

    private static void field(StringBuilder sb, String key, String value) {
        sb.append('"').append(key).append("\":\"").append(value.replace("\\", "\\\\").replace("\"", "\\\""))
                .append("\",");
    }

    private static void numberField(StringBuilder sb, String key, long value) {
        sb.append('"').append(key).append("\":").append(value).append(',');
    }

    private static String render(List<Line> lines) {
        return lines.stream().sorted(Comparator.comparing(l -> l.at().toInstant()))
                .map(Line::text).collect(Collectors.joining("\n", "", "\n"));
    }

    /** Data/hora de referencia do conjunto, util para testes. */
    public OffsetDateTime referenceTime() {
        return at(12, 0).toOffsetDateTime();
    }
}
