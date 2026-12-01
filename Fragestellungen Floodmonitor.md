# Fragestellungen Floodmonitor

### Was sind die Hauptmerkmale von JSON?

JSON (JavaScript Object Notation) ist ein kompaktes Datenformat zum Austausch von Daten zwischen Anwendungen. Seine Hauptmerkmale sind:

- **Lesbarkeit:** Es basiert auf reinem Text und ist sowohl für Menschen leicht lesbar als auch für Maschinen einfach zu verarbeiten.

- **Struktur:** Daten werden als **Schlüssel-Wert-Paare** und geordnete **Listen** organisiert.

- **Sprachunabhängigkeit:** Obwohl es aus JavaScript stammt, wird es von fast allen Programmiersprachen nativ unterstützt.

- **Geringer Overhead:** Es verzichtet auf überflüssige Tags, was zu kleinen Dateigrößen und schneller Datenübertragung führt.

- **Feste Datentypen:** Es unterstützt direkt Strings, Zahlen, Booleans , `null`, Objekte und Arrays.

### Was sind die Hauptmerkmale von XML?

XML (Extensible Markup Language) ist eine Auszeichnungssprache zur strukturierten Darstellung und Speicherung von Daten. Seine Hauptmerkmale sind:

- **Erweiterbarkeit:** Es gibt keine fest vorgegebenen Befehle – du definierst deine eigenen Tags, passend zu deinen Daten.

- **Hierarchische Baumstruktur:** Daten werden verschachtelt organisiert, wobei jedes Dokument genau ein übergeordnetes Wurzelelement besitzt.

- **Strenge Syntaxregeln:** Jedes geöffnete Tag muss wieder geschlossen werden, was eine eindeutige Struktur garantiert .

- **Validierbarkeit:** Über Schemata wie **XSD** oder **DTD** lässt sich exakt festlegen, welche Elemente und Datentypen erlaubt sind, um Daten automatisch auf Fehler zu prüfen.

- **Plattform- und Sprachunabhängigkeit:** Als reines Textformat kann XML von nahezu jedem System und jeder Programmiersprache gelesen und geschrieben werden.

- **Attribute und Metadaten:** Elemente können neben ihrem eigentlichen Inhalt zusätzliche Informationen in Form von Attributen tragen.

### Wie unterscheidet die Applikation in diesem Beispiel, ob die Rückgabewerte in JSON oder XML zurückgegeben werden?

Der Client gibt im HTTP-Headerdas gewünschte Format an, zum Beispiel `application/json` oder `application/xml`. Spring wandelt das Java-Objekt automatisch in dieses Format um.

### Was zeichnet ein REST Interface aus und warum wird es heute sehr oft als standardisierte Schnittstelle verwendet?

Ein **REST-Interface** ist eine Programmierschnittstelle, die den Datenaustausch zwischen Systemen über das normale Web-Protokoll regelt.

**Was REST auszeichnet:**

- **Ressourcen-Adressen:** Jedes Datenobjekt hat eine eigene URL.

- **Standard-Befehle:** Es nutzt bekannte HTTP-Methoden wie `GET` , `POST` , `PUT` und `DELETE`.

- **Zustandslosigkeit:** Jede Anfrage steht für sich allein; der Server merkt sich keine vorherigen Sitzungsdaten.

- **Flexibles Format:** Daten werden meist im kompakten **JSON**-Format übertragen.

**Warum es heute der Standard ist:**

- **Einfach & schnell:** Es nutzt bestehende Web-Technologien ohne komplizierten Zusatz-Overhead.

- **Plattformunabhängig:** Jede Programmiersprache und jedes Gerät versteht HTTP und JSON problemlos.

- **Leicht skalierbar:** Durch die Zustandslosigkeit lassen sich Anfragen einfach auf beliebig viele Server verteilen.

### Was ist der Unterschied zwischen den HTTP Methoden GET, POST, PUT und PATCH?

Die vier HTTP-Methoden entsprechen den klassischen Datenbank-Operationen (**CRUD**: Create, Read, Update, Delete) für Ressourcen auf einem Server:

| **Methode** | **Aktion**                        | **Zweck & Verhalten**                                                                                                       | **Beispiel**       |
| ----------- | --------------------------------- | --------------------------------------------------------------------------------------------------------------------------- | ------------------ |
| **GET**     | **Lesen** (Read)                  | Ruft Daten vom Server ab, ohne sie zu verändern. Mehrfaches Ausführen liefert dasselbe Ergebnis.                            | `GET /kunden/42`   |
| **POST**    | **Erstellen** (Create)            | Sendet neue Daten an den Server, um eine neue Ressource anzulegen. Mehrfaches Senden erzeugt mehrere Einträge.              | `POST /kunden`     |
| **PUT**     | **Vollständig ersetzen** (Update) | Überschreibt eine bestehende Ressource **komplett** mit den gesendeten Daten. Fehlende Felder werden geleert/überschrieben. | `PUT /kunden/42`   |
| **PATCH**   | **Teilweise ändern** (Update)     | Aktualisiert nur **einzelne Felder** einer bestehenden Ressource. Alle anderen Daten bleiben unverändert.                   | `PATCH /kunden/42` |

### Ich will eine neue Request Methode / Pfad in meinem REST Interface zur Verfügung stellen, welche Stellen des Quellcodes muss ich verändern?

Um einen neuen REST-Endpunkt hinzuzufügen, passt du in der Regel diese **4 Stellen** im Code an:

1. **Router / Controller:** Den neuen Pfad  und die HTTP-Methode registrieren.

2. **Datenmodell (DTO):** Definieren, wie die erwarteten Eingabe- oder Ausgabedaten  aufgebaut sind und sie validieren.

3. **Service :** Die eigentliche Funktion schreiben, die die Anfrage verarbeitet.

4. **Datenbank / Repository:**  Die passende Datenbankabfrage hinzufügen, falls Daten gespeichert oder gelesen werden müssen.

### Kann man OpenAPI und Swagger vergleichen? Wenn ja, dann vergleichen Sie beide Themengebiete. Wenn nein, dann begründe die Antwort.

**Ja, man kann sie vergleichen – allerdings nicht als Konkurrenten, sondern wie ein Bauplan zu den Bauwerkzeugen.**

Früher war „Swagger“ der Name für beides. Heute sind die Rollen klar getrennt: **OpenAPI** ist der offene Standard (die Spezifikation), während **Swagger** eine Sammlung von Software-Tools ist, die diesen Standard umsetzen.

| **Merkmal**                  | **OpenAPI **                                                                         | **Swagger **                                                                                     |
| ---------------------------- | ------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------ |
| **Was ist es?**              | Ein **offener Standard** , um REST-APIs maschinenlesbar zu beschreiben.              | Eine **Sammlung von Tools**  von SmartBear.                                                      |
| **Aufgabe**                  | Definiert das Format , wie Endpunkte, Parameter und Antworten aufgebaut sein müssen. | Hilft Entwicklern, OpenAPI-Dateien zu schreiben, zu visualisieren und Code daraus zu generieren. |
| **Bekannteste Bestandteile** | **OpenAPI Specification ** , verwaltet von der *Linux Foundation*.                   | **Swagger UI** , **Swagger Editor**, **Swagger Codegen**.                                        |
| **Abhängigkeit**             | Unabhängig – kann auch mit vielen anderen Tools  genutzt werden.                     | Baut direkt auf der OpenAPI-Spezifikation auf, um sie nutzbar zu machen.                         |

**Kurz gesagt:** Mit **OpenAPI** schreibst du die Beschreibung deiner API , und mit **Swagger**  machst du daraus eine schicke, interaktive Webseite zum Testen.

### Wo liegt im folgenden Code-Snippet der Fehler? Begründe die Antwort.

Der Hauptfehler ist ein Verstoß gegen die **REST-Prinzipien**:

1. **Falsche HTTP-Methode :** `GET` darf nur Daten abrufen, niemals neue Datensätze erstellen (Gefahr durch Browser-Prefetching/Crawler). Zum Erstellen gehört **`POST`**.

2. **Verb in der URL :** REST-URLs benennen nur Ressourcen (Substantive). Die Aktion („Hinzufügen“) wird bereits durch `POST` ausgedrückt.

3. **Parameter in der URL :** Neue Objekte werden in REST sauber als JSON im Body übergeben, nicht ungeschützt über URL-Parameter.

**Korrekt:**

```
@PostMapping("/stations")
public ResponseEntity<Station> createStation(@RequestBody Station station) {
    Station saved = stationService.save(station);
    return ResponseEntity.status(HttpStatus.CREATED).body(saved);
}
```


