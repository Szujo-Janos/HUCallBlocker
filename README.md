# HU Call Blocker

Magyar nyelvű, reklámmentes hívásvédelmi alkalmazás Android 10 vagy újabb rendszerre. Internetkapcsolat és felhasználói fiók nélkül működik.

## Főbb funkciók

- Külföldi, nemzetközi előhívójú hívások automatikus blokkolása.
- Magyar (+36) számok és engedélyezett névjegyek átengedése.
- Országonként beállítható kivételek.
- Saját engedélyezett és tiltott telefonszámok kezelése.
- Az utolsó 100 blokkolt hívás naplózása országjelzéssel, zászlóval és a tiltás okával.
- Gyors engedélyezés vagy tiltás közvetlenül a naplóból.
- Kapcsolható védelem, állapotsori jelzés és animált védelmi áttekintés.
- Automatikus világos és sötét megjelenés az Android rendszerbeállítása alapján.

A működéshez engedélyezni kell az Android hívásszűrési szerepkörét. A saját tiltólista az Android által átadott hívásoknál elsőbbséget élvez. Névjegyengedély nélkül a rendszer a mentett névjegyek hívásait nem adja át a szűrőnek. Az országfelismerés a hívószám számozási tervén alapul, nem a hívó tényleges tartózkodási helyén.

**Fejlesztő:** Szujó János

## 1.2.5 – Build 22

- Kiadási R8 kód- és erőforrás-optimalizálás, obfuszkálás.
- Egységes telefonszám-normalizálás és hibás formátumok biztonságos átengedése.
- Pontosabb névjegyengedély-tájékoztatás és adatmentes helyi hibajelzések.
- Automatikusan frissülő helyi napló, rövidebb kezdőanimáció.
- Kibővített egységtesztek és CI-ben archivált R8 mapping.

A meglévő mentett szabályok és naplóformátum változatlanok.

## 1.3.0 – Build 23

- Időzített szüneteltetés (15 perc, 1/4/24 óra), határidő alapú automatikus visszaállás.
- Telefonszám előnézete az éles szűrő közös döntési logikájával.
- Védelmi állapotellenőrzés és közvetlen jogosultsági műveletek.
- Helyi összesített, napi, havi és 7 napos statisztikák; országok és ismétlődő hívók az utolsó 100 naplóbejegyzésből.
- Nem kér új rendszerengedélyt. A háttérben az Android késleltetheti az állapotjelzés frissítését, de a következő hívásnál a határidő az irányadó.

## 1.4.0 – Build 25

- Három szabadon menthető védelmi profil, megerősített alkalmazással és törléssel.
- JSON mentés és visszaállítás a rendszer fájlválasztójával, méret- és szabályellenőrzéssel; a hívásnapló nem része a mentésnek.
- Android gyorsbeállítási csempe, zárolt készüléken feloldást kér a kapcsoláshoz.
- Kezdőképernyős állapotwidget, érintésre megnyitja az alkalmazást.
- A profil és a mentés visszaállítása nem változtatja a védelem kapcsolóját vagy a szünet határidejét. A fájl nem titkosított.
- A Build 24 tervezett funkciói ebben a kiadásban szerepelnek; a 24-es buildszám kimaradt.

## 1.4.1 – Build 26

- A 24-es terv befejezése: valódi, megerősítéssel alkalmazható normál, szigorú és utazási előbeállítás, kereshető utazási országválasztással.
- Négy saját mentési hely (Normál, Szigorú, Utazás, Egyéni); a korábbi profilok megmaradnak. A 2-es mentésformátum a 26-os buildben olvassa az 1-es mentéseket is, a korábbi app nem olvassa a 2-es formátumot.
- Csempe hozzáadása alkalmazáson belül Android 13-tól; widget kihelyezése támogatott kezdőképernyőn. Régebbi vagy nem támogatott készüléken kézi útmutató.
- A profilok előbeállításai megőrzik a saját tiltó- és engedélyezőlistákat; nem változtatják meg a védelem kapcsolóját vagy szüneteltetését.
- A gyorskapcsoló módosításai nyitott alkalmazásban is frissülnek; a szűrés egységes szabálypillanatképet használ.

## 1.4.2 – Build 27

- A hívásszűrés háttérszálon fut; 3,5 másodperces belső határidő és egyszeri válasz. Időtúllépés vagy túlterhelés esetén átengedjük a hívást.
- Felesleges névjegykeresések elkerülése, állapotfrissítések összevonása.
- Szigorúbb mentésformátum-ellenőrzés és következetes naplózási nap.
- Gradle gyorsítótár, átmeneti HTTP-hibáknál korlátozott újrapróbálkozás, tesztjelentés-archiválás.
- Kiadás előtt ellenőrizendő az aláírt R8 release valódi készüléken; nincs új engedély vagy funkcióbővítés.
