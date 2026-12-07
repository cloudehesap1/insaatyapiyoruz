# BRICKFORGE: USTA İNŞAATÇI

Android için yatay ekranlı, 3D voxel inşaat ve tuğla üretim simülasyonu. Toprağı kaz, çamuru kar,
tuğlanı kalıba dök, güneşte kurut, fırında pişir; evler, depolar, fabrikalar inşa et; malzeme sat,
sipariş teslim et, makine ve araç al.

- Tamamen çevrimdışı, tek oyunculu, menüler Türkçe
- Yerel OpenGL ES 3.0 motoru (Java + Kotlin), harici oyun motoru yok
- Bütün dokular, sesler ve modeller kodla üretilir (kopya asset yok)

![Gündüz](docs/onizleme_day.jpg)
![Atölye alanı](docs/onizleme_work.jpg)

*Görseller oyunun kendi dünya verisi ve gölgelendiricileriyle bilgisayarda (WebGL2) çizildi; arayüz katmanı görünmüyor.*

## APK'yı indir ve kur (yalnızca telefon)

1. Telefonda şu bağlantıyı aç: **https://github.com/cloudehesap1/insaatyapiyoruz/releases/latest/download/BrickForge.apk**
2. İnen `BrickForge.apk` dosyasına dokun ve **Yükle**'ye bas (gerekirse tarayıcıya "bilinmeyen uygulama yükleme" izni ver).
3. Yeni sürümler aynı imzayla derlenir; eski sürümün üzerine güncelleme olarak kurulur, kayıtların kaybolmaz.

Her `main` dalına gönderimde GitHub Actions APK'yı derler ve yeni bir sürüm (Releases) yayınlar.

## Kontroller

| Yer | Kontrol |
|---|---|
| Sol alt | Hareket joystick'i (sonuna kadar it = koş, geri çek = geri geri yürü) |
| Ekranın sağı | Parmakla sürükle = kamerayı döndür · İki parmak = yakınlaştır/uzaklaştır |
| Kısa dokunma | Dokunduğun blok yüzeyine seçili bloğu koy (Minecraft mantığı) |
| Basılı tutma | Dokunduğun bloğu kır |
| Kır / Koy | Ekran ortasındaki nişangahtaki hedefe göre çalışır |
| Döndür | Kapı, pencere, merdiven, çatıyı 90° döndür |
| İnşa Kamera | Omuz üstü, inşaata uygun kamera açısı |
| Alt orta | 9 gözlü hızlı erişim çubuğu (uzun bas = envanter) |
| Sağ üst panel | Yaklaştığın istasyona göre değişen eylem düğmeleri (⟳ olanlar basılı tutulur) |

## Tuğla üretim zinciri

1. **Kürek** ile toprak veya kil kaz (kil göletin çevresinde ve kil ocağında, gri bloklar).
2. **Kova** ile gölete yaklaş, **Su Al**.
3. **Karıştırma Teknesi**: toprak/kil dök, su ekle, **Karıştır** (basılı tut). İdeal kıvam: 2 katı + 1 su oranı.
4. **Kalıbı** zemine koy: Çamur Doldur → Sıkıştır → Yüzeyi Düzle → Fazlayı Temizle → Kalıbı Kaldır.
   Yerde gerçek yaş tuğlalar kalır, kalıp bir sonraki hücreye kayar.
5. Tuğlalar güneşte kurur ve renk değiştirir. Gece ve bulut yavaşlatır, yağmur açıktaki yaş tuğlaya zarar verir.
   Erken taşınan tuğla şekil kaybedebilir. Kurutma rafları ve kapalı kurutma alanı hızlandırır/korur.
6. **Tuğla Fırını** (Atölye Tezgahında 16 kuru tuğla + 8 taştan yapılır): tuğla yükle, odun ekle, ateş yak.
   850–1050°C aralığında tut; yetersiz ya da aşırı pişirme kaliteyi düşürür.
7. Pişmiş tuğla ile inşa et ya da köydeki **Pazar Tezgahında** sat.

## Teknik yapı

```
app/src/main/java/com/brickforge/game/
  MainActivity.kt          Android girişi (Kotlin), tam ekran yatay
  core/                    Saf Java oyun mantığı (Android'e bağımsız, başsız test edilebilir)
    World, WorldGen        Chunk tabanlı 128x64x128 voxel dünya, arazi/köy/nehir üretimi
    VoxelRay, Player       Grid ışın izleme (yüz algılama), AABB fizik, otomatik zıplama
    StructuralIntegrity    Destek yayılımı: ağırlık, konsol sınırı, desteksiz bloklar çöker
    Destruction            Düşen parçalar, zincirleme çökme, malzemeye özgü kırılma
    Trough, MoldStation, DryingSystem, Rack, Kiln, Bench, Mixer, Press   Üretim sistemleri
    Vehicle, Economy, Quests, SaveSystem, TimeWeather, Particles
    ChunkMesher            Görünmeyen yüz ayıklama + köşe AO
    TextureAtlas, SoundSynth, CharacterPose   Prosedürel doku, ses ve animasyon
  render/                  OpenGL ES 3.0: chunk VBO, görüş konisi ayıklama, gölge haritası (PCF),
                           gökyüzü + bulut, su, parçacıklar, toplu kutu çizimi
  ui/                      HUD, joystick, menüler, ana menü, ayarlar
  audio/                   SoundPool ile sentezlenmiş sesler ve ortam döngüleri
tools/headless-test/       Oyun mantığını bilgisayarda doğrulayan test
```

Grafik ayarları: **Düşük** (gölgesiz, kısa görüş, düşük çözünürlük), **Orta**, **Yüksek**.
