package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.analysis.detector.BruteForceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.DataExfiltrationDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ExposedRemoteServiceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ImpossibleTravelDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.IpMacConflictDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.LateralMovementDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.OffHoursAccessDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PasswordSprayDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PortScanDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PrivilegeChangeDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.UnknownDeviceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.VlanSegregationDetector;
import com.coopshield.soc.logaudit.domain.model.Asset;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.GeoLocation;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.coopshield.soc.logaudit.TestRecords.BUSINESS;
import static com.coopshield.soc.logaudit.TestRecords.NIGHT;
import static com.coopshield.soc.logaudit.TestRecords.base;
import static com.coopshield.soc.logaudit.TestRecords.context;
import static com.coopshield.soc.logaudit.TestRecords.firewall;
import static com.coopshield.soc.logaudit.TestRecords.flow;
import static com.coopshield.soc.logaudit.TestRecords.login;
import static com.coopshield.soc.logaudit.domain.analysis.AnalysisContext.CONNECTION_ALLOWED;
import static com.coopshield.soc.logaudit.domain.analysis.AnalysisContext.CONNECTION_DENIED;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cada detector com um caso positivo (deve gerar achado) e um negativo logo
 * abaixo do limite (nao pode gerar falso positivo).
 */
class DetectorsTest {

    private static final GeoLocation CURITIBA = new GeoLocation("BR", "Curitiba", -25.43, -49.27);
    private static final GeoLocation LISBOA = new GeoLocation("PT", "Lisboa", 38.72, -9.14);
    private static final GeoLocation SAO_PAULO = new GeoLocation("BR", "Sao Paulo", -23.55, -46.63);

    @Nested
    class BruteForce {

        @Test
        void fiveFailuresThenSuccessIsCriticalCompromise() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                records.add(login("ana", "203.0.113.9", Outcome.FAILURE, BUSINESS.plusSeconds(i * 30L)));
            }
            records.add(login("ana", "203.0.113.9", Outcome.SUCCESS, BUSINESS.plusSeconds(200)));

            List<AuditFinding> findings = new BruteForceDetector().detect(context(records));

            assertThat(findings).singleElement().satisfies(f -> {
                assertThat(f.riskLevel()).isEqualTo(RiskLevel.CRITICAL);
                assertThat(f.title()).contains("comprometida");
                assertThat(f.evidenceCount()).isEqualTo(6);
                assertThat(f.mitreTechnique()).contains("T1110");
                assertThat(f.isoControls()).anyMatch(c -> c.startsWith("A.8.5"));
            });
        }

        @Test
        void fourFailuresIsBelowThreshold() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                records.add(login("ana", "203.0.113.9", Outcome.FAILURE, BUSINESS.plusSeconds(i * 30L)));
            }
            assertThat(new BruteForceDetector().detect(context(records))).isEmpty();
        }

        @Test
        void failuresSpreadBeyondTheWindowDoNotCount() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                records.add(login("ana", "10.0.0.5", Outcome.FAILURE, BUSINESS.plusSeconds(i * 15 * 60L)));
            }
            assertThat(new BruteForceDetector().detect(context(records))).isEmpty();
        }
    }

    @Nested
    class PasswordSpray {

        @Test
        void oneSourceFailingAgainstFiveAccountsIsSpraying() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                records.add(login("user" + i, "203.0.113.66", Outcome.FAILURE, BUSINESS.plusSeconds(i * 60L)));
            }
            assertThat(new PasswordSprayDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.mitreTechnique()).contains("T1110.003"));
        }

        @Test
        void fourAccountsIsBelowThreshold() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                records.add(login("user" + i, "203.0.113.66", Outcome.FAILURE, BUSINESS.plusSeconds(i * 60L)));
            }
            assertThat(new PasswordSprayDetector().detect(context(records))).isEmpty();
        }
    }

    @Nested
    class PortScan {

        @Test
        void tenDistinctPortsInFiveMinutesIsAScan() {
            List<LogRecord> records = new ArrayList<>();
            for (int port = 1; port <= 10; port++) {
                records.add(firewall(CONNECTION_DENIED, "203.0.113.5", null, null, "172.16.50.10", port,
                        BUSINESS.plusSeconds(port * 10L)));
            }
            assertThat(new PortScanDetector().detect(context(records))).singleElement().satisfies(f -> {
                assertThat(f.mitreTactic()).isEqualTo("Reconnaissance");
                assertThat(f.killChainPhase()).contains("Reconhecimento");
            });
        }

        @Test
        void internalScanIsClassifiedAsDiscovery() {
            List<LogRecord> records = new ArrayList<>();
            for (int port = 1; port <= 10; port++) {
                records.add(firewall(CONNECTION_DENIED, "10.10.20.5", null, 20, "10.10.10.10", port,
                        BUSINESS.plusSeconds(port * 10L)));
            }
            assertThat(new PortScanDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.mitreTechnique()).contains("T1046"));
        }

        @Test
        void ninePortsIsNotAScan() {
            List<LogRecord> records = new ArrayList<>();
            for (int port = 1; port <= 9; port++) {
                records.add(firewall(CONNECTION_DENIED, "203.0.113.5", null, null, "172.16.50.10", port,
                        BUSINESS.plusSeconds(port * 10L)));
            }
            assertThat(new PortScanDetector().detect(context(records))).isEmpty();
        }
    }

    @Nested
    class ExposedRemoteService {

        @Test
        void acceptedRdpFromInternetIsFlagged() {
            List<LogRecord> records = List.of(firewall(CONNECTION_ALLOWED, "203.0.113.5", null, null, "172.16.50.20",
                    3389, BUSINESS));
            assertThat(new ExposedRemoteServiceDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.title()).contains("RDP"));
        }

        @Test
        void blockedRdpOrPublicHttpsIsNotFlagged() {
            List<LogRecord> records = List.of(
                    firewall(CONNECTION_DENIED, "203.0.113.5", null, null, "172.16.50.20", 3389, BUSINESS),
                    firewall(CONNECTION_ALLOWED, "203.0.113.5", null, null, "172.16.50.10", 443, BUSINESS));
            assertThat(new ExposedRemoteServiceDetector().detect(context(records))).isEmpty();
        }
    }

    @Nested
    class ImpossibleTravel {

        @Test
        void curitibaToLisbonInOneHourIsImpossible() {
            List<LogRecord> records = List.of(
                    login("rob", "10.0.0.1", Outcome.SUCCESS, BUSINESS, CURITIBA),
                    login("rob", "192.0.2.44", Outcome.SUCCESS, BUSINESS.plusSeconds(3600), LISBOA));
            assertThat(new ImpossibleTravelDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.description()).contains("km/h"));
        }

        @Test
        void curitibaToSaoPauloInFiveHoursIsPlausible() {
            List<LogRecord> records = List.of(
                    login("rob", "10.0.0.1", Outcome.SUCCESS, BUSINESS, CURITIBA),
                    login("rob", "198.51.100.5", Outcome.SUCCESS, BUSINESS.plusSeconds(5 * 3600), SAO_PAULO));
            assertThat(new ImpossibleTravelDetector().detect(context(records))).isEmpty();
        }

        @Test
        void haversineDistanceIsAccurate() {
            double km = ImpossibleTravelDetector.distanceKm(CURITIBA, LISBOA);
            assertThat(km).isBetween(7_500.0, 8_500.0);
        }
    }

    @Nested
    class OffHours {

        @Test
        void nightLoginIsFlaggedAndBusinessLoginIsNot() {
            List<LogRecord> records = List.of(
                    login("ana", "10.0.0.5", Outcome.SUCCESS, NIGHT),
                    login("bia", "10.0.0.6", Outcome.SUCCESS, BUSINESS));
            assertThat(new OffHoursAccessDetector().detect(context(records))).singleElement().satisfies(f -> {
                assertThat(f.affectedUsers()).containsExactly("ana");
                assertThat(f.evidenceCount()).isEqualTo(1);
            });
        }

        @Test
        void serviceAccountRaisesLikelihood() {
            List<LogRecord> records = List.of(login("svc-backup", "10.0.0.5", Outcome.SUCCESS, NIGHT));
            assertThat(new OffHoursAccessDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.likelihood()).isEqualTo(4));
        }
    }

    @Nested
    class PrivilegeChange {

        @Test
        void grantByServiceAccountAtNightIsCritical() {
            LogRecord grant = base(LogSourceType.AUTHENTICATION, "privilege-grant", Outcome.SUCCESS, NIGHT)
                    .userName("svc-backup").targetUserName("ana").build();
            assertThat(new PrivilegeChangeDetector().detect(context(List.of(grant)))).singleElement()
                    .satisfies(f -> assertThat(f.riskLevel()).isEqualTo(RiskLevel.CRITICAL));
        }

        @Test
        void grantByAdminInBusinessHoursIsStillReportedButLower() {
            LogRecord grant = base(LogSourceType.AUTHENTICATION, "privilege-grant", Outcome.SUCCESS, BUSINESS)
                    .userName("marina.souza").targetUserName("ana").build();
            assertThat(new PrivilegeChangeDetector().detect(context(List.of(grant)))).singleElement()
                    .satisfies(f -> assertThat(f.riskLevel()).isEqualTo(RiskLevel.MEDIUM));
        }
    }

    @Nested
    class Layer2 {

        private final Asset workstation = new Asset("A1", "WS-FIN-005", "02:1a:2b:1e:00:0f", "10.10.30.15", 30,
                "Financeiro", 3);

        @Test
        void sameIpWithDifferentMacThanInventoryIsArpSpoofing() {
            List<LogRecord> records = List.of(firewall(CONNECTION_ALLOWED, "10.10.30.15", "02:99:00:00:0b:ad", 30,
                    "10.10.10.20", 445, NIGHT));
            List<AuditFinding> findings = new IpMacConflictDetector().detect(context(records, List.of(workstation)));
            assertThat(findings).singleElement().satisfies(f -> {
                assertThat(f.mitreTechnique()).contains("T1557.002");
                assertThat(f.description()).contains("02:99:00:00:0b:ad").contains("02:1a:2b:1e:00:0f");
            });
        }

        @Test
        void vpnClientsAreIgnoredBecauseTheMacIsTheConcentrators() {
            List<LogRecord> records = List.of(
                    firewall(CONNECTION_ALLOWED, "10.10.200.14", "02:aa:00:00:00:01", 200, "10.10.10.20", 445, NIGHT),
                    firewall(CONNECTION_ALLOWED, "10.10.200.14", "02:aa:00:00:00:02", 200, "10.10.10.20", 445, NIGHT));
            assertThat(new IpMacConflictDetector().detect(context(records))).isEmpty();
        }

        @Test
        void unknownMacIsFlaggedOnlyWhenThereIsAnInventory() {
            List<LogRecord> records = List.of(firewall(CONNECTION_ALLOWED, "10.10.99.23", "02:99:00:00:0b:ad", 99,
                    "10.10.10.20", 445, NIGHT));
            assertThat(new UnknownDeviceDetector().detect(context(records))).isEmpty();
            assertThat(new UnknownDeviceDetector().detect(context(records, List.of(workstation)))).singleElement()
                    .satisfies(f -> assertThat(f.mitreTechnique()).contains("T1200"));
        }

        @Test
        void upstreamRouterMacOfExternalTrafficIsNotAnUnknownDevice() {
            List<LogRecord> records = List.of(firewall(CONNECTION_DENIED, "203.0.113.5", "02:00:5e:00:00:01", null,
                    "172.16.50.10", 22, NIGHT));
            assertThat(new UnknownDeviceDetector().detect(context(records, List.of(workstation)))).isEmpty();
        }

        @Test
        void guestVlanReachingServerIsSegregationFailure() {
            List<LogRecord> records = List.of(
                    firewall(CONNECTION_ALLOWED, "10.10.99.23", null, 99, "10.10.10.20", 445, NIGHT),
                    firewall(CONNECTION_DENIED, "10.10.99.24", null, 99, "10.10.10.20", 445, NIGHT));
            assertThat(new VlanSegregationDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.evidenceCount()).isEqualTo(1));
        }
    }

    @Nested
    class LateralAndExfiltration {

        @Test
        void smbToFiveInternalHostsIsLateralMovement() {
            List<LogRecord> records = new ArrayList<>();
            for (int host = 1; host <= 5; host++) {
                records.add(firewall(CONNECTION_ALLOWED, "10.10.200.14", null, 200, "10.10.10." + host, 445,
                        NIGHT.plusSeconds(host * 30L)));
            }
            assertThat(new LateralMovementDetector().detect(context(records))).singleElement()
                    .satisfies(f -> assertThat(f.mitreTactic()).isEqualTo("Lateral Movement"));
        }

        @Test
        void adminAccessToFourServersIsNotLateralMovement() {
            List<LogRecord> records = new ArrayList<>();
            for (int host = 1; host <= 4; host++) {
                records.add(firewall(CONNECTION_ALLOWED, "10.10.40.11", null, 40, "10.10.10." + host, 3389,
                        BUSINESS.plusSeconds(host * 30L)));
            }
            assertThat(new LateralMovementDetector().detect(context(records))).isEmpty();
        }

        @Test
        void sixHundredMegabytesToOneExternalDestinationIsExfiltration() {
            List<LogRecord> records = List.of(
                    flow("10.10.10.20", "203.0.113.66", 300L * 1024 * 1024, NIGHT),
                    flow("10.10.10.20", "203.0.113.66", 300L * 1024 * 1024, NIGHT.plusSeconds(60)));
            assertThat(new DataExfiltrationDetector().detect(context(records))).singleElement().satisfies(f -> {
                assertThat(f.title()).contains("600.0 MB");
                assertThat(f.riskLevel()).isEqualTo(RiskLevel.CRITICAL);
            });
        }

        @Test
        void manySmallFlowsToDifferentSitesAreNormalBrowsing() {
            List<LogRecord> records = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                records.add(flow("10.10.20.11", "198.51.100." + i, 20L * 1024 * 1024, BUSINESS.plusSeconds(i)));
            }
            assertThat(new DataExfiltrationDetector().detect(context(records))).isEmpty();
        }
    }
}
