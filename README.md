# az-qr

[![CI](https://github.com/RovshanDev/az-qr/actions/workflows/ci.yml/badge.svg)](https://github.com/RovshanDev/az-qr/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

AZQR ödəniş kodunun mətnini (payload) yaradan və oxuyan, asılılığı olmayan Java kitabxanası.

*Dependency-free Java library that builds and parses AZQR (EMV merchant-presented) QR payloads for Azerbaijan.*

> **Status:** v0.1.0. 23 test keçir. Real bank tətbiqi ilə hələ yoxlanmayıb: aşağıdakı məhdudiyyətlərə bax.

## Problem

Mərkəzi Bank 12 noyabr 2025-ci ildə [AZQR koda dair tələbləri](https://uploads.cbar.az/assets/95c2381e5afe293429f981933.pdf) təsdiq etdi. AZQR kodu EMV QR (Merchant-Presented Mode) formatındadır: hər sahə `ID + uzunluq + dəyər` şəklində yazılır, sonda CRC yoxlama cəmi olur. Kafe və onlayn mağaza sistemləri hər sifariş üçün məbləği olan (dinamik) kod yaratmalıdır. Bu formatı əl ilə yığmaq asandır, səhv yığmaq isə daha asandır: bir uzunluq səhv olsa, bank tətbiqi kodu oxumur.

## Həll

```mermaid
flowchart LR
    A[Azqr.dynamicCode] --> B[AzqrBuilder]
    B -->|build: bütün qaydalar yoxlanır| C[AzqrCode]
    C -->|toPayload| D["000201010212...6304CRC"]
    D -->|Azqr.parse: CRC + sahələr| C
```

- `AzqrCode` record-dur: obyekt yaranırsa, deməli bütün qaydalara uyğundur (konstruktor yoxlayır).
- Statik kod (sahə 01 = `11`): unikal ID yoxdur, yalnız Merchant ID, BIC yoxdur.
- Dinamik kod (sahə 01 = `12`): 20 simvolluq unikal ID məcburidir; verilməsə, təsadüfi yaradılır.
- Valyuta default `944` (AZN), ölkə `AZ`.
- Məbləğ həmişə iki onluq rəqəmlə yazılır: `12.40`, `5.00`.
- Ad və şəhər (59, 60) ASCII olmalıdır; Azərbaycan hərfləri üçün sahə 64 (alternativ dil).
- Kitabxananın modelləşdirmədiyi sahələr (məs. 02–25, 28–51, 80–99) `extraField` ilə əlavə olunur və `parse` zamanı itmir.

## İstifadə

JitPack ilə:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.RovshanDev</groupId>
    <artifactId>az-qr</artifactId>
    <version>v0.1.0</version>
</dependency>
```

Bir sifariş üçün kod:

```java
String payload = Azqr.dynamicCode()
        .merchantId("123456789")          // AZQR təchizatçısı (bank) verir
        .mcc("5812")                      // restoran
        .merchantName("Kafe Lezzet")
        .merchantCity("Baku")
        .alternateLanguage("az", "Kafe Ləzzət", "Bakı")
        .amount(new BigDecimal("12.40"))
        .referenceNumber("ORD-1042")      // sahə 62/05
        .build()
        .toPayload();
```

Bu mətni istənilən QR kitabxanası ilə (məsələn ZXing) şəklə çevirmək olar.

Oxumaq:

```java
AzqrCode code = Azqr.parse(payload);   // CRC səhvdirsə AzqrException
code.amount();          // 12.40
code.additionalData().referenceNumber();   // ORD-1042
```

## Dəstəklənən sahələr

| ID | Sahə | Qeyd |
|---|---|---|
| 00 | Format | `01` |
| 01 | Statik / dinamik | `11` / `12` |
| 26 | AZQR əsas məlumat | 00 versiya, 03 unikal ID, 04 terminal növü, 06/07 yaranma/bitmə vaxtı |
| 27 | Satıcının identifikatoru | 00 növ (Merchant ID / IBAN), 01 dəyər, 02 BIC (ilk 4 hərf) |
| 52 | MCC | 4 rəqəm |
| 53 | Valyuta | `944` |
| 54 | Məbləğ | ödəyici özü yazırsa, olmur |
| 58, 59, 60, 61 | Ölkə, ad, şəhər, poçt indeksi | |
| 62 | Əlavə məlumat | 01 invoys, 05 istinad nömrəsi, 07 terminal, 08 təsvir |
| 64 | Alternativ dil | 00 dil, 01 ad, 02 şəhər |
| 63 | CRC | ISO/IEC 13239, polinom `1021`, başlanğıc `FFFF` |

## Məhdudiyyətlər

- **Real ödəniş üçün Merchant ID bankdan alınır.** Bu kitabxana yalnız kodun mətnini yaradır; pulu bank qəbul edir.
- **Real bank tətbiqi ilə yoxlanmayıb.** Testlər Mərkəzi Bankın sənədindəki cədvələ və müstəqil (Python) CRC hesablamasına əsaslanır. Bank tətbiqi ilə sınaqdan keçirsəniz, nəticəni [issue](https://github.com/RovshanDev/az-qr/issues) kimi yazın.
- Sənəddə 02–25 (kart sxemləri), 28–35 (Mərkəzi Bank) və 36–40 (Ani Ödənişlər Sistemi) sahələri ayrılıb. Onların daxili quruluşu bu kitabxanada modelləşdirilməyib, `extraField` ilə olduğu kimi əlavə olunur.
- Şablonların (26, 27, 62, 64) tanınmayan alt sahələri `parse` zamanı nəzərə alınmır.
- 55–57 (bəxşiş/komissiya) sahələri yalnız `extraField` kimi; qaydaları yoxlanmır.
- Sahə 26/03-ün uzunluğu sənəddə 20 simvol kimi verilib, RFC 4122 UUID isə 36 simvoldur. Kitabxana sənədə uyğun olaraq 20 hərf/rəqəm istifadə edir.

## Lisenziya

[MIT](LICENSE)
