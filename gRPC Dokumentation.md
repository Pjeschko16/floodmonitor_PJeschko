# gRPC-Dokumentation – Flood Monitor

Diese Dokumentation beschreibt die gRPC-Erweiterung des Flood-Monitor-Projekts, ihre Verwendung und bekannte Einschränkungen. Antworten auf die fachlichen gRPC-Fragen stehen separat in [gRPC_Fragestellungen.md](gRPC_Fragestellungen.md).

## Überblick

Die Spring-Boot-Anwendung stellt zwei Schnittstellen bereit:

| Schnittstelle | Adresse (Standard) | Verwendung |
| --- | --- | --- |
| REST und Webdashboard | `http://localhost:8080` | Browser, REST-Clients, JSON/XML |
| gRPC | `localhost:9090` | Native gRPC-Clients, zum Beispiel der Python-CLI |

Der Python-Client ruft den gRPC-Server direkt auf. REST wird dabei nicht als Zwischenstation verwendet. Beide Schnittstellen nutzen dieselben Stationen, Messwerte, Simulation und fachlichen Services.

gRPC ist keine Webseite. `http://localhost:9090` im Browser aufzurufen ist kein geeigneter Funktionstest: Der Browser sendet einen normalen Webaufruf, während der Server gRPC über HTTP/2 erwartet. Ist der Server aus, erscheint `ERR_CONNECTION_REFUSED`; ist er an, liefert der Port trotzdem keine normale HTML-Seite. Verwende für gRPC den Python-Client.

## Projektdateien

| Datei oder Ordner | Aufgabe |
| --- | --- |
| `src/main/proto/flood_monitor.proto` | gRPC-Vertrag mit Methoden, Nachrichten, Feldern und Enums |
| `build.gradle` | Abhängigkeiten sowie automatische Java-Protobuf/gRPC-Codegenerierung |
| `src/main/java/com/example/floodmonitor/grpc/GrpcServer.java` | Startet den gRPC-Netty-Server und bindet seinen Lebenszyklus an Spring |
| `src/main/java/com/example/floodmonitor/grpc/FloodMonitorGrpcService.java` | Implementiert die RPC-Methoden und delegiert an die Fachlogik |
| `src/main/java/com/example/floodmonitor/grpc/GrpcMapper.java` | Wandelt Domain-Modelle in Protobuf-Nachrichten um |
| `src/main/java/com/example/floodmonitor/service/SimulationService.java` | Gemeinsame Simulation, Filter, Warnstufen und Messwert-Listener |
| `client/floodmonitor_cli.py` | Python-Kommandozeilenclient |
| `client/requirements.txt` | Python-Abhängigkeiten für Client und Protobuf-Codegenerierung |
| `src/test/java/com/example/floodmonitor/FloodMonitorGrpcIntegrationTests.java` | gRPC-Integrationstests über generierte Stubs und In-Process-Transport |

Die Java-Nachrichten und gRPC-Stubs werden beim Gradle-Build aus der Proto-Datei generiert. Generierte Java-Dateien liegen unter `build/` und sollen nicht manuell bearbeitet werden. Die Python-Dateien `flood_monitor_pb2.py` und `flood_monitor_pb2_grpc.py` werden lokal aus derselben Proto-Datei generiert und sind nicht im Repository eingecheckt.

## Vertrag und RPC-Methoden

Die Proto-Datei verwendet `syntax = "proto3"`, das Paket `floodmonitor.v1`, `java_multiple_files = true` und `google.protobuf.Timestamp`.

| RPC | Typ | Funktion |
| --- | --- | --- |
| `ListStations` | Unary | Stationen mit optionalen Fluss-, Aktivstatus- und Warnstufenfiltern abrufen |
| `GetStation` | Unary | Eine Station anhand ihrer ID abrufen |
| `GetLatestMeasurement` | Unary | Den neuesten gespeicherten Messwert einer Station abrufen |
| `ListMeasurements` | Unary | Messhistorie mit Zeitbereich, Limit und Warnstufe abrufen |
| `ListAlerts` | Unary | Aktuelle Warnungen mit Fluss- und Warnstufenfilter abrufen |
| `SubscribeMeasurements` | Server-Streaming | Nach der Anmeldung neu erzeugte Messwerte empfangen |

Verwendete Enums:

- `WarningLevel`: `NORMAL`, `WARNING`, `CRITICAL`, `UNKNOWN` sowie `WARNING_LEVEL_UNSPECIFIED` als nicht gesetzter Filterwert.
- `StationStatus`: `ONLINE`, `MAINTENANCE`, `OFFLINE` sowie `STATION_STATUS_UNSPECIFIED`.

### Filter, Defaults und Validierung

- **Stationen:** `river`, `is_active`, `warning_level`. `is_active` ist presence-aware: nicht gesetzt bedeutet „nicht filtern“, `false` filtert inaktive Stationen.
- **Historie:** erforderliche `station_id`, optionale `from`/`to`, `limit` und `warning_level`. Das Standardlimit ist 100, gültig sind 1 bis 1000. `from` darf nicht nach `to` liegen.
- **Alerts:** optionale Filter `river` und `warning_level`.
- **Subscription:** erforderliche `station_id` und optionaler `warning_level`.

Leere IDs und ungültige Filter oder Limits ergeben `INVALID_ARGUMENT`; unbekannte Stationen ergeben `NOT_FOUND`. Bei historischen Zeiträumen werden nur Messwerte der angegebenen Station berücksichtigt. Eine leere Trefferliste ist eine erfolgreiche Antwort mit null Elementen.

## Server starten und konfigurieren

Im Projektordner muss der Server mit dem Gradle-Wrapper gestartet werden:

```powershell
.\gradlew.bat bootRun
```

Das Terminal bleibt geöffnet, solange der Server läuft. Die REST-Anwendung lauscht standardmäßig auf Port `8080`, der gRPC-Server auf Port `9090`. Der gRPC-Port lässt sich über `grpc.server.port` oder die Umgebungsvariable `GRPC_SERVER_PORT` ändern. Beispiel:

```powershell
$env:GRPC_SERVER_PORT = "9191"
.\gradlew.bat bootRun
```

Danach muss ein Client denselben Zielport verwenden, zum Beispiel mit `--target localhost:9191`. Mit `Ctrl+C` im Serverterminal wird die Anwendung beendet.

Ein erfolgreicher Start des REST-Servers allein ist noch kein gRPC-Test. Die gRPC-Bean startet im selben Prozess. Falls der konfigurierte Port belegt ist, schlägt der Spring-Start mit einem Bind-Fehler fehl.

## Python-Client einrichten

Die folgenden Befehle im **Projektstammordner** ausführen (also dort, wo `build.gradle` liegt):

```powershell
py -m pip install -r client/requirements.txt
py -m grpc_tools.protoc -I src/main/proto --python_out=client --grpc_python_out=client src/main/proto/flood_monitor.proto
```

Danach liegen die generierten Python-Dateien im Ordner `client`. Wenn `grpc_tools` fehlt, zuerst die Installation ausführen. Wenn `flood_monitor_pb2` beim Start nicht gefunden wird, den Protobuf-Generierungsbefehl aus dem Projektstamm wiederholen.

Der Client wird ebenfalls vom Projektstamm aus gestartet:

```powershell
py client/floodmonitor_cli.py stations
```

Der gRPC-Server muss gleichzeitig in einem zweiten Terminal laufen.

## Python-CLI verwenden

| Befehl | Beispiel |
| --- | --- |
| Stationen auflisten | `py client/floodmonitor_cli.py stations` |
| Stationen nach Aktivstatus filtern | `py client/floodmonitor_cli.py stations --active false` |
| Stationen nach Fluss filtern | `py client/floodmonitor_cli.py stations --river Donau` |
| Nach Warnstufe filtern | `py client/floodmonitor_cli.py stations --level WARNING` |
| Eine Station abrufen | `py client/floodmonitor_cli.py station 1` |
| Neueste Messung abrufen | `py client/floodmonitor_cli.py latest 1` |
| Historie mit Limit abrufen | `py client/floodmonitor_cli.py history 1 --limit 10` |
| Historie nach Zeit und Warnstufe filtern | `py client/floodmonitor_cli.py history 1 --from "2026-12-15T15:00:00+01:00" --to "2026-12-15T16:00:00+01:00" --level WARNING` |
| Alerts abrufen | `py client/floodmonitor_cli.py alerts` |
| Alerts nach Warnstufe und Fluss filtern | `py client/floodmonitor_cli.py alerts --level CRITICAL --river Donau` |
| Live-Messungen abonnieren | `py client/floodmonitor_cli.py subscribe 1` |
| Subscription nach Warnstufe filtern | `py client/floodmonitor_cli.py subscribe 1 --level WARNING` |

Unary-Aufrufe haben standardmäßig ein 10-Sekunden-Timeout. Mit `--timeout 20` kann es für den jeweiligen Befehl angepasst werden. Das Abo wird mit `Ctrl+C` beendet. Bei einem unbekannten Stationsnamen oder einer unbekannten ID zeigt der Client beispielsweise `gRPC-Fehler NOT_FOUND` an; das ist die erwartete Fehlerantwort des Servers.

## Live-Streaming und gemeinsame Simulation

Das Öffnen einer Subscription startet **keinen** neuen Simulator. Alle Abonnenten beobachten dieselbe Spring-Simulation und erhalten nur Messwerte, die nach der Registrierung ihres Abos gespeichert werden. Es gibt keinen Replay der Historie. Optional kann der Stream nach Station und Warnstufe gefiltert werden.

Der Server registriert einen Listener bei der `SimulationService`. Die Registrierung ist nebenläufigkeitsfest. Bei Clientabbruch oder Ablauf der gRPC-Deadline wird der Listener entfernt. Die Weitergabe ist synchron und verwendet keine wartende Queue. Dadurch wächst kein unbeschränkter Puffer; ein langsamer Empfänger kann allerdings den Simulationsaufruf verzögern.

Wenn eine Station inaktiv, offline oder in Wartung ist, kann das Abo offen bleiben und auf neue Messungen warten. Ein erfolgreich angezeigtes `Abonniert` bedeutet daher, dass das Abo akzeptiert wurde, nicht, dass sofort eine Messung eintreffen muss.

## Simulation, Akku und Warnstufen

Die Simulation verwendet fünf Startstationen mit IDs `1` bis `5` und Flüssen Donau, Donau, Salzach, Mur und Inn. Das Simulationsintervall ist über `simulation.interval` einstellbar und beträgt standardmäßig 10 Sekunden.

- Der neue Wasserstand baut auf dem vorherigen Wert auf. Regen beeinflusst den Wasserstand tendenziell nach oben; der Pegel bleibt mindestens null.
- Der Durchfluss orientiert sich am Wasserstand.
- Der Akku beginnt bei 100 % und sinkt pro Simulationslauf zufällig um 0,1 bis 0,5 Prozentpunkte.
- Sobald der Akkustand unter 10 % fällt, wechselt die Station zu `MAINTENANCE`. Stationen in `MAINTENANCE`, `DEACTIVATED` oder `FAILED` werden bei weiteren Läufen übersprungen; es entstehen keine neuen Messungen. Der Akku wird nicht automatisch geladen und die Station kehrt nicht automatisch in den Betrieb zurück.
- Wird eine Station beim Start des Servers neu angelegt, beginnt sie wieder mit vollem Akku. Die Datenhaltung ist In-Memory.

Die Warnstufe wird serverseitig berechnet. Die Pegelschwellen sind 3,0 m für `WARNING` und 4,2 m für `CRITICAL`. Zusätzlich löst die bestehende Frühwarnregel `WARNING` aus, wenn die Basisstufe `NORMAL` wäre und Niederschlag über 15 mm/h sowie ein Pegelanstieg über 0,08 m pro Simulationsintervall vorliegen. Bei einer Station, für die keine gültige neue Messung mehr erzeugt wird, setzt die Simulation die Stationswarnstufe beim nächsten Lauf auf `UNKNOWN`.

Für aktuelle Alerts ist das maximale Alter des letzten Messwerts über `measurement.max-age` konfigurierbar, Standard 30.000 ms. Diese Altersprüfung gilt für die Alert-Liste. Die Datenmodelle und übrigen Listen geben gespeicherte Messwerte zurück; sie verändern keine historische Warnstufe nachträglich.

Das erklärt auch eine Anzeige mit `MAINTENANCE` und `UNKNOWN`: Die Station hat die Akkuschwelle unterschritten; in den folgenden Simulationstakten entstehen keine Messungen mehr und die aktuelle Warnstufe wird `UNKNOWN`. Die übrigen Messwertfelder und ihr Zeitstempel können dann den letzten gespeicherten Messwert darstellen und entsprechend älter sein. Bei fünf Stationen kann es nach längerer Laufzeit alle Stationen betreffen. Zum erneuten Simulieren mit frischen Akkus die Anwendung beenden und neu starten.

## Statuscodes und Fehler

| Situation | gRPC-Status |
| --- | --- |
| Erfolg | `OK` |
| Fehlende ID, ungültiger Zeitraum, Filter oder Limit | `INVALID_ARGUMENT` |
| Station oder Messwert nicht vorhanden | `NOT_FOUND` |
| Deadline abgelaufen | `DEADLINE_EXCEEDED` |
| Client bricht ab | `CANCELLED` |
| Unerwarteter Serverfehler | `INTERNAL` |
| Serverdienst nicht erreichbar | typischerweise `UNAVAILABLE` |

Fehlerdetails sollen eine verständliche Beschreibung enthalten, keine Stacktraces. Der gRPC-Service mappt die bekannten `ApiException`-Fehler und gibt bei unbekannten Laufzeitfehlern eine allgemeine `INTERNAL`-Antwort zurück. Authentifizierung ist derzeit nicht implementiert; `UNAUTHENTICATED` und `PERMISSION_DENIED` werden daher nicht als Projektfunktion angeboten.

## Testen und typische Probleme

### Funktionstest

1. Server mit `bootRun` starten und das Fenster offen lassen.
2. In einem zweiten Fenster im Projektstamm Python-Abhängigkeiten installieren und Stubs generieren.
3. `stations`, `station 1`, `latest 1` und `history 1 --limit 10` aufrufen.
4. `subscribe 1` starten. Bei einer aktiven Station auf die nächsten Messungen warten und mit `Ctrl+C` abbrechen.
5. Den Server weiterlaufen lassen, während Tests gestartet werden.

Port 9090 lässt sich vom zweiten PowerShell-Fenster prüfen:

```powershell
Test-NetConnection localhost -Port 9090
```

`TcpTestSucceeded: True` bedeutet, dass eine TCP-Verbindung zum Port möglich ist. Der eigentliche gRPC-Funktionstest erfolgt über den Python-Client, nicht im Browser.

### Automatisierte Tests

```powershell
.\gradlew.bat test
```

Die gRPC-Integrationstests verwenden generierte Blocking-Stubs und einen In-Process-Server für Stationsliste, Filter-Präsenz, NOT_FOUND und Mapping des neuesten Messwerts. Die REST-Tests starten ebenfalls den Spring-Kontext. Dafür verwenden sie `grpc.server.port=0` (zufälliger freier Port), damit sie nicht mit einem gleichzeitig laufenden Entwicklungsserver auf Port 9090 kollidieren.

Die Testdateien enthalten nicht alle in der ursprünglichen Aufgabenstellung aufgezählten Fälle. Insbesondere braucht das Streaming, Cancellation/Deadline, Filtergrenzen, Schwellenwerte und kontrollierte Simulation noch zusätzliche Integrationstests. Ein erfolgreicher bisheriger Testlauf deckt diese Fälle daher nicht automatisch ab.

### Häufige Meldungen

| Meldung / Symptom | Bedeutung und nächster Schritt |
| --- | --- |
| `ModuleNotFoundError: No module named 'grpc'` | Python-Abhängigkeiten fehlen; `py -m pip install -r client/requirements.txt` im Projektstamm ausführen. |
| `No module named 'grpc_tools'` | Installation von `grpcio-tools` fehlt oder ist fehlgeschlagen; requirements installieren. |
| `No module named 'flood_monitor_pb2'` | Python-Stubs fehlen; `grpc_tools.protoc`-Befehl oben aus dem Projektstamm ausführen. |
| Enum-Ausgabe-`AttributeError` | Die Python-Protobuf-Bindings liefern Enum-Werte als Ganzzahlen; der aktuelle Client wandelt sie über die generierten Enum-Wrapper in Namen um. |
| `NOT_FOUND` für eine unbekannte ID | Erwartetes Ergebnis für eine Station, die es nicht gibt. |
| `Connection refused` / `UNAVAILABLE` | Prüfen, ob `bootRun` noch läuft, ob der Port übereinstimmt und ob der Serverstart erfolgreich war. |
| Browser zeigt `ERR_CONNECTION_REFUSED` auf `localhost:9090` | Browser ist kein gRPC-Client; außerdem prüfen, ob der Server läuft. Für REST das Dashboard auf Port 8080 öffnen. |
| `Address already in use` bei Tests | Ein anderer Prozess belegt den konfigurierten Port. REST-Tests verwenden inzwischen Port 0; gRPC-Integrationstests verwenden In-Process. |
| Subscription sagt „Abonniert“, aber es kommen keine Werte | Das Abo kann offen sein, während die Station keine Messwerte erzeugt, zum Beispiel in `MAINTENANCE`. Eine neue Serverinstanz legt die In-Memory-Stationen mit vollem Akku erneut an. |

## Verwandte Dokumentation

- [gRPC-Fragestellungen und Antworten](gRPC_Fragestellungen.md)
- [Projekt-README](README.md)
- [Proto-Vertrag](src/main/proto/flood_monitor.proto)
