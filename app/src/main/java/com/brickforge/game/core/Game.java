package com.brickforge.game.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Oyunun merkezi: bütün sistemleri birbirine bağlar. Tamamen saf Java (Android'e bağımlı değil),
 * böylece masaüstünde başsız test edilebilir. Bütün durum değişiklikleri bu nesne üzerinden ve
 * "synchronized(game)" altında yapılır.
 */
public final class Game implements Destruction.Listener {
    public static final int MENU_NONE = 0, MENU_INVENTORY = 1, MENU_CRAFT = 2, MENU_BUILD = 3, MENU_SHOP = 4, MENU_QUESTS = 5,
            MENU_UPGRADES = 6, MENU_MAP = 7, MENU_SELL = 8;
    public static final float REACH = 6.5f;
    public static final int BASE_CAPACITY = 60;

    public World world;
    public WorldGen worldGen;
    public final Player player = new Player();
    public final CameraRig cam = new CameraRig();
    public final Inventory inv = new Inventory();
    public final Particles parts = new Particles();
    public final Destruction destruction = new Destruction();
    public StructuralIntegrity integrity;
    public final DryingSystem drying = new DryingSystem();
    public final List<Station> stations = new ArrayList<>();
    public final List<Vehicle> vehicles = new ArrayList<>();
    public final Economy economy = new Economy();
    public final Quests quests = new Quests();
    public final Quests.Stats stats = new Quests.Stats();
    public final Upgrades upgrades = new Upgrades();
    public final TimeWeather time = new TimeWeather();
    public int money = 150;
    public int seed = 1234;
    public int buckets = 1;
    public int crates;
    public float playTime;

    // görüntü
    public float aspect = 16f / 9f;
    public final float[] view = new float[16], proj = new float[16], viewProj = new float[16], invViewProj = new float[16];

    // girdi
    public float joyX, joyY;
    public boolean breakHeld;
    public boolean touchBreakActive;
    public float touchNdcX, touchNdcY;
    public int rotOffset;

    // hedefleme
    public final VoxelRay aim = new VoxelRay();
    public boolean aimHit;
    public int previewX, previewY, previewZ, previewRot;
    public boolean previewValid, previewShow;
    public String previewReason = "";
    public int breakX = -1, breakY, breakZ;
    public float breakProgress;
    public Station focusStation;
    public Vehicle focusVehicle;
    public Vehicle driving;
    public List<DryingSystem.Brick> focusBricks = new ArrayList<>();
    public boolean nearWater, nearMarket;
    public Economy.Order deliverable;
    public boolean aimDoor;

    // arayüze giden olaylar
    public final List<String> messages = new ArrayList<>();
    public final List<Float> messageTimes = new ArrayList<>();
    private final Map<String, Float> onceTimers = new HashMap<>();
    public int menuRequest = MENU_NONE;
    public final int[] soundQueue = new int[64];
    public final float[] soundVol = new float[64];
    public int soundCount;
    public final float[] loopVolume = new float[Sfx.LOOP_COUNT];
    private boolean questCheckPending;
    private final List<int[]> pendingChecks = new ArrayList<>();
    private float autosaveTimer;
    public boolean saveRequested;
    public float shake;

    private final List<float[]> colliders = new ArrayList<>();
    private boolean collidersDirty = true;

    // ------------------------------------------------------------------ kurulum
    public void newGame(int seed) {
        this.seed = seed;
        world = new World();
        worldGen = new WorldGen(world, seed);
        worldGen.generate();
        integrity = new StructuralIntegrity(world);
        integrity.recomputeAll();
        parts.setWorld(world);
        parts.clear();
        destruction.clear();
        stations.clear();
        vehicles.clear();
        drying.bricks.clear();
        inv.clear();
        money = 150;
        buckets = 1;
        inv.add(Items.KUREK, 1); inv.add(Items.KAZMA, 1); inv.add(Items.BALYOZ, 1); inv.add(Items.KOVA, 1);
        inv.add(Items.KALIP_1, 1); inv.add(Items.EL_ARABASI, 1); inv.add(Items.KARISTIRMA_KUREGI, 1);
        inv.hotbar[0] = Items.KUREK; inv.hotbar[1] = Items.KAZMA; inv.hotbar[2] = Items.BALYOZ; inv.hotbar[3] = Items.KOVA;
        inv.hotbar[4] = Items.KALIP_1; inv.hotbar[5] = Items.EL_ARABASI; inv.hotbar[6] = 0; inv.hotbar[7] = 0; inv.hotbar[8] = 0;
        inv.selected = 0;
        Trough t = new Trough(); t.x = 54; t.z = 69; t.y = groundY(54, 69); stations.add(t);
        Bench b = new Bench(); b.x = 58; b.z = 72; b.y = groundY(58, 72); stations.add(b);
        for (Station s : stations) clearFootprint(s);
        player.x = WorldGen.SPAWN_X + 0.5f; player.z = WorldGen.SPAWN_Z + 0.5f;
        player.y = world.topSolid(WorldGen.SPAWN_X, WorldGen.SPAWN_Z) + 1.01f;
        player.yaw = (float) Math.PI;
        cam.yaw = (float) Math.PI * 0.85f; cam.pitch = 0.4f; cam.snap();
        time.time = 0.29f; time.day = 1; time.weather = TimeWeather.CLEAR;
        quests.current = 0; quests.allDone = false;
        stats.fromArray(new int[13]);
        stats.contractsUnlocked = false;
        economy.offers.clear(); economy.active.clear(); economy.offerTimer = 30f;
        java.util.Arrays.fill(world.zoneOwned, false); world.zoneOwned[0] = true;
        playTime = 0;
        collidersDirty = true;
        msg("Hoş geldin usta! İlk iş: kürekle toprak kaz.");
    }

    /** Yükleme sonrası türetilmiş durumları yeniler. */
    public void afterLoad() {
        integrity = new StructuralIntegrity(world);
        parts.setWorld(world);
        parts.clear();
        destruction.clear();
        crates = 0;
        for (int i = 0; i < world.blocks.length; i++) if (world.blocks[i] == Blocks.DEPO) crates++;
        world.markAllDirty();
        collidersDirty = true;
        cam.snap();
        driving = null;
        player.driving = false;
    }

    public int groundY(int x, int z) { return world.topSolid(x, z) + 1; }

    private void clearFootprint(Station s) {
        for (int x = s.x; x < s.x + s.sx; x++) for (int z = s.z; z < s.z + s.sz; z++)
            for (int y = s.y; y < s.y + 3; y++) if (world.get(x, y, z) != Blocks.AIR) world.set(x, y, z, Blocks.AIR, 0);
    }

    public int capacity() {
        int c = BASE_CAPACITY + crates * 50;
        if (inv.total(Items.EL_ARABASI) > 0) c += upgrades.bigBarrow ? 80 : 40;
        return c;
    }

    // ------------------------------------------------------------------ mesajlar ve ses
    public void msg(String s) {
        messages.add(s);
        messageTimes.add(4.5f);
        while (messages.size() > 4) { messages.remove(0); messageTimes.remove(0); }
    }

    public void msgOnce(String key, String s) {
        Float t = onceTimers.get(key);
        if (t != null && t > 0) return;
        onceTimers.put(key, 20f);
        msg(s);
    }

    public void sound(int id, float x, float y, float z) {
        float d = (float) Math.sqrt((x - player.x) * (x - player.x) + (y - player.y) * (y - player.y) + (z - player.z) * (z - player.z));
        float v = 1f / (1f + d * d * 0.012f);
        if (v < 0.04f || soundCount >= soundQueue.length) return;
        soundQueue[soundCount] = id;
        soundVol[soundCount] = v;
        soundCount++;
    }

    public void requestMenu(int m) { menuRequest = m; }
    public void questCheck() { questCheckPending = true; }
    public void questCheckLater() { questCheckPending = true; }

    public void facePlayerTo(float x, float z) {
        player.yaw = (float) Math.atan2(x - player.x, z - player.z);
    }

    // ------------------------------------------------------------------ girdi
    public void setJoystick(float x, float y) { joyX = x; joyY = y; }
    public void jump() { player.jumpRequested = true; }
    public void rotatePlacement() { rotOffset = (rotOffset + 1) & 3; sound(Sfx.CLICK, player.x, player.y, player.z); }
    public void toggleBuildCam() { cam.buildMode = !cam.buildMode; }
    public void selectHotbar(int i) { inv.selected = GameMath.clamp(i, 0, 8); breakProgress = 0; sound(Sfx.CLICK, player.x, player.y, player.z); }

    public int selected() { return inv.selectedItem(); }

    public boolean selectedPlaceable() {
        int it = selected();
        if (it <= 0 || inv.total(it) <= 0) return false;
        return Items.BLOCK[it] > 0 || Items.KIND[it] == Items.K_KIT || Items.isMold(it) || Items.KIND[it] == Items.K_WET;
    }

    // ------------------------------------------------------------------ ana döngü
    public void update(float dt) {
        if (world == null) return;
        if (dt > 0.05f) dt = 0.05f;
        playTime += dt;
        time.update(dt);
        for (int i = messageTimes.size() - 1; i >= 0; i--) {
            float t = messageTimes.get(i) - dt;
            if (t <= 0) { messageTimes.remove(i); messages.remove(i); } else messageTimes.set(i, t);
        }
        for (Map.Entry<String, Float> e : onceTimers.entrySet()) e.setValue(e.getValue() - dt);

        // hareket (kameraya göre)
        float fx = cam.fx, fz = cam.fz;
        float fl = (float) Math.sqrt(fx * fx + fz * fz);
        if (fl > 1e-4f) { fx /= fl; fz /= fl; }
        float rx = -fz, rz = fx;
        float jl = (float) Math.sqrt(joyX * joyX + joyY * joyY);
        if (driving != null) {
            driving.update(dt, world, joyY, -joyX);
            player.x = driving.x; player.y = driving.y + 0.9f; player.z = driving.z; player.yaw = driving.yaw;
            player.driving = true;
            player.update(dt, world, null);
        } else {
            player.moveX = rx * joyX + fx * joyY;
            player.moveZ = rz * joyX + fz * joyY;
            player.running = jl > 0.92f;
            player.backward = joyY < -0.55f && Math.abs(joyX) < 0.45f;
            player.faceYaw = (float) Math.atan2(fx, fz);
            if (player.backward) player.running = false;
            if (collidersDirty) rebuildColliders();
            player.update(dt, world, colliders);
            if (player.stepEvent) sound(Sfx.STEP, player.x, player.y, player.z);
            if (player.landEvent) { sound(Sfx.THUD, player.x, player.y, player.z); parts.blockBurst(world.get(GameMath.floor(player.x), GameMath.floor(player.y - 0.5f), GameMath.floor(player.z)), player.x, player.y + 0.1f, player.z, false); }
        }

        cam.update(dt, world, player.x, player.y, player.z, driving != null ? 1.2f : (player.crouch ? 1.2f : 1.55f));
        computeMatrices();
        updateAim(dt);
        updateBreaking(dt);

        for (Station s : stations) s.update(dt, this);
        drying.update(dt, this);
        economy.update(dt, this);
        destruction.update(dt, world, parts, this);
        collectPickups();
        processPendingChecks();
        if (time.rain > 0.05f) parts.rain(player.x, player.y, player.z, dt, time.rain);
        parts.update(dt);
        updateLoops();
        shake *= Math.max(0, 1f - dt * 6f);
        if (questCheckPending) { questCheckPending = false; while (quests.check(this)) { /* zincir */ } }
        autosaveTimer += dt;
        if (autosaveTimer > 60f) { autosaveTimer = 0; saveRequested = true; }
    }

    /** Ana menü arka planı: kamera araziyi yavaşça dolaşır. */
    public void updateAttract(float dt) {
        if (world == null) return;
        time.update(dt);
        cam.yaw += dt * 0.05f;
        cam.pitch = 0.36f;
        cam.distTarget = 26f;
        cam.buildMode = false;
        cam.update(dt, world, 66f, 21f, 66f, 3f);
        computeMatrices();
        for (Station s : stations) s.anim += dt;
        if (time.rain > 0.05f) parts.rain(cam.tx, cam.ty, cam.tz, dt, time.rain);
        parts.update(dt);
    }

    /** Menü açıkken: oyun durur, yalnızca kamera matrisleri güncellenir. */
    public void updateCameraOnly(float dt) {
        if (world == null) return;
        cam.update(dt, world, player.x, player.y, player.z, driving != null ? 1.2f : 1.55f);
        computeMatrices();
    }

    private void rebuildColliders() {
        colliders.clear();
        for (Station s : stations) if (s.type != Station.MOLD) colliders.add(s.box());
        for (Vehicle v : vehicles) {
            if (v == driving) continue;
            float hl = Vehicle.LENGTH[v.type] * 0.4f, hw = Vehicle.WIDTH[v.type] * 0.45f;
            float r = Math.max(hl, hw) * 0.8f;
            colliders.add(new float[]{v.x - r, v.y, v.z - r, v.x + r, v.y + 1.6f, v.z + r});
        }
        collidersDirty = false;
    }

    public void markCollidersDirty() { collidersDirty = true; }

    private void computeMatrices() {
        GameMath.perspective(proj, (float) Math.toRadians(62), aspect, 0.1f, 220f);
        float sx = 0, sy = 0;
        if (shake > 0.01f) { sx = (float) Math.sin(playTime * 61f) * shake * 0.08f; sy = (float) Math.sin(playTime * 47f) * shake * 0.08f; }
        GameMath.lookAt(view, cam.ex + sx, cam.ey + sy, cam.ez, cam.ex + cam.fx + sx, cam.ey + cam.fy + sy, cam.ez + cam.fz, 0, 1, 0);
        GameMath.mul(viewProj, proj, view);
        GameMath.invert(invViewProj, viewProj);
    }

    /** NDC (-1..1) noktasından dünya ışını: out = {ox,oy,oz,dx,dy,dz} */
    public void screenRay(float ndcX, float ndcY, float[] out) {
        float[] near = unproject(ndcX, ndcY, -1f), far = unproject(ndcX, ndcY, 1f);
        out[0] = near[0]; out[1] = near[1]; out[2] = near[2];
        out[3] = far[0] - near[0]; out[4] = far[1] - near[1]; out[5] = far[2] - near[2];
    }

    private float[] unproject(float x, float y, float z) {
        float[] m = invViewProj;
        float ox = m[0] * x + m[4] * y + m[8] * z + m[12];
        float oy = m[1] * x + m[5] * y + m[9] * z + m[13];
        float oz = m[2] * x + m[6] * y + m[10] * z + m[14];
        float ow = m[3] * x + m[7] * y + m[11] * z + m[15];
        return new float[]{ox / ow, oy / ow, oz / ow};
    }

    private final float[] rayTmp = new float[6];

    /** Işını (kamera ya da dokunma) dünyaya atar ve oyuncuya erişim mesafesinde mi bakar. */
    private boolean castFrom(float ndcX, float ndcY, VoxelRay r) {
        screenRay(ndcX, ndcY, rayTmp);
        boolean h = r.cast(world, rayTmp[0], rayTmp[1], rayTmp[2], rayTmp[3], rayTmp[4], rayTmp[5], 40f, 0);
        if (!h) return false;
        float hx = r.x + 0.5f, hy = r.y + 0.5f, hz = r.z + 0.5f;
        float d = (float) Math.sqrt((hx - player.x) * (hx - player.x) + (hy - player.y - 1.2f) * (hy - player.y - 1.2f) + (hz - player.z) * (hz - player.z));
        return d <= REACH;
    }

    private final VoxelRay touchRay = new VoxelRay();

    private void updateAim(float dt) {
        aimHit = driving == null && castFrom(0, 0, aim);
        computePreview(aim, aimHit);
        // bağlam: istasyon, tuğla, araç, su, müşteri
        focusStation = null;
        float best = 2.8f;
        for (Station s : stations) {
            float dx = Math.max(Math.max(s.x - player.x, player.x - (s.x + s.sx)), 0);
            float dz = Math.max(Math.max(s.z - player.z, player.z - (s.z + s.sz)), 0);
            float d = (float) Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(player.y - s.y) > 2.5f) continue;
            boolean aimed = aimHit && s.occupies(aim.x, aim.y + 1, aim.z);
            if (aimed) d -= 1f;
            if (d < best) { best = d; focusStation = s; }
        }
        focusBricks.clear();
        if (aimHit && aim.face == 3) {
            focusBricks.addAll(drying.atCell(aim.x, aim.y + 1, aim.z));
        }
        if (focusBricks.isEmpty()) {
            int px = GameMath.floor(player.x), pz = GameMath.floor(player.z), py = GameMath.floor(player.y + 0.1f);
            float fx = (float) Math.sin(player.yaw), fz = (float) Math.cos(player.yaw);
            int ax = GameMath.floor(player.x + fx * 0.9f), az = GameMath.floor(player.z + fz * 0.9f);
            focusBricks.addAll(drying.atCell(ax, py, az));
            if (focusBricks.isEmpty()) focusBricks.addAll(drying.atCell(px, py, pz));
        }
        focusVehicle = null;
        if (driving == null) for (Vehicle v : vehicles) {
            if (Math.hypot(v.x - player.x, v.z - player.z) < 3.2f) { focusVehicle = v; break; }
        }
        // su yakınlığı (kova)
        nearWater = false;
        if (aimHit || true) {
            VoxelRay wr = touchRay;
            screenRay(0, 0, rayTmp);
            if (wr.castWater(world, rayTmp[0], rayTmp[1], rayTmp[2], rayTmp[3], rayTmp[4], rayTmp[5], 18f)) {
                float d = (float) Math.hypot(wr.x + 0.5f - player.x, wr.z + 0.5f - player.z);
                nearWater = d < 4.5f;
            }
            if (!nearWater) {
                int px = GameMath.floor(player.x), pz = GameMath.floor(player.z), py = GameMath.floor(player.y);
                outer:
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -2; dy <= 0; dy++)
                    if (world.get(px + dx, py + dy, pz + dz) == Blocks.WATER) { nearWater = true; break outer; }
            }
        }
        nearMarket = Math.hypot(player.x - (worldGen.marketX + 0.5f), player.z - (worldGen.marketZ + 0.5f)) < 6f;
        deliverable = null;
        for (Economy.Order o : economy.active) {
            WorldGen.House h = worldGen.houses.get(o.house);
            if (Math.hypot(player.x - (h.doorX + 0.5f), player.z - (h.doorZ + 0.5f)) < 4f) { deliverable = o; break; }
        }
        aimDoor = aimHit && aim.block == Blocks.KAPI;
    }

    private void computePreview(VoxelRay r, boolean hit) {
        previewShow = false;
        previewValid = false;
        previewReason = "";
        if (!hit || !selectedPlaceable()) return;
        int it = selected();
        int x = r.x, y = r.y, z = r.z;
        int face = r.face;
        if (Blocks.REPLACEABLE[r.block]) face = 3;
        else {
            int[] n = VoxelRay.FACE_N[Math.max(0, r.face)];
            x += n[0]; y += n[1]; z += n[2];
        }
        previewX = x; previewY = y; previewZ = z;
        previewShow = true;
        // yön: oyuncuya bakan
        float fx = -cam.fx, fz = -cam.fz;
        int rot = Math.abs(fz) >= Math.abs(fx) ? (fz > 0 ? 0 : 2) : (fx > 0 ? 1 : 3);
        previewRot = (rot + rotOffset) & 3;
        previewValid = canPlaceAt(it, x, y, z, face);
    }

    private boolean canPlaceAt(int it, int x, int y, int z, int face) {
        if (!World.inBounds(x, y, z) || y < 1 || y >= World.SY - 1) { previewReason = "Dünya sınırı"; return false; }
        int cur = world.get(x, y, z);
        if (cur != Blocks.AIR && !Blocks.REPLACEABLE[cur]) { previewReason = "Dolu"; return false; }
        boolean blueprint = isBlueprintCell(x, y, z);
        if (!world.owns(x, z) && !blueprint) { previewReason = "Bu arazi sana ait değil"; return false; }
        if (Items.BLOCK[it] > 0) {
            if (player.intersectsCell(x, y, z) && driving == null) { previewReason = "Karakter orada"; return false; }
            for (Station s : stations) if (s.occupies(x, y, z)) { previewReason = "İstasyon var"; return false; }
            if (drying.countAtCell(x, y, z) > 0) { previewReason = "Tuğlalar var"; return false; }
            return true;
        }
        // istasyon/kalıp/yaş tuğla: zemine (üst yüze) konur
        if (face != 3) { previewReason = "Düz zemine koy"; return false; }
        if (Items.KIND[it] == Items.K_WET) {
            if (drying.countAtCell(x, y, z) >= 4) { previewReason = "Bu hücre dolu"; return false; }
            for (Station s : stations) if (s.occupies(x, y, z)) return false;
            return isFreeGround(x, y, z);
        }
        int sx = 1, sz = 1;
        if (Items.isMold(it)) sx = Items.moldSize(it) > 4 ? 2 : 1;
        else {
            Station tmp = makeStationFromKit(it);
            if (tmp != null) { sx = tmp.sx; sz = tmp.sz; }
        }
        for (int dx = 0; dx < sx; dx++) for (int dz = 0; dz < sz; dz++) {
            if (!isFreeGround(x + dx, y, z + dz)) { previewReason = "Alan yetersiz"; return false; }
            if (!world.owns(x + dx, z + dz)) { previewReason = "Bu arazi sana ait değil"; return false; }
            if (player.intersectsCell(x + dx, y, z + dz)) { previewReason = "Karakter orada"; return false; }
            if (drying.countAtCell(x + dx, y, z + dz) > 0) { previewReason = "Tuğlalar var"; return false; }
        }
        return true;
    }

    /** Hücre boş ve altında katı zemin var mı. */
    public boolean isFreeGround(int x, int y, int z) {
        int b = world.get(x, y, z);
        if (b != Blocks.AIR && !Blocks.isPlant(b)) return false;
        int below = world.get(x, y - 1, z);
        if (below == Blocks.AIR || !Blocks.SOLID[below] || Blocks.SHAPE[below] != Blocks.S_CUBE) return false;
        for (Station s : stations) if (s.occupies(x, y, z)) return false;
        return true;
    }

    public boolean isBlueprintCell(int x, int y, int z) {
        Quests.Quest q = quests.active();
        if (q == null || q.bp == null) return false;
        for (int[] c : q.bp.cells) if (c[0] == x && c[1] == y && c[2] == z) return true;
        return false;
    }

    /** Hücrenin üstünde çatı/kapalı alan var mı (yağmur koruması). */
    public boolean roofAbove(int x, int y, int z) {
        for (int yy = y + 1; yy < Math.min(World.SY, y + 7); yy++) {
            int b = world.get(x, yy, z);
            if (b != Blocks.AIR && b != Blocks.WATER && !Blocks.isPlant(b) && Blocks.SOLID[b]) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ yerleştirme
    /** Nişangahtaki önizlemeye yerleştir. */
    public void placeAtCrosshair() {
        if (driving != null) return;
        if (!aimHit) {
            if (selected() == Items.KOVA) fillWater();
            return;
        }
        placeWith(aim);
    }

    /** Dokunulan noktadaki yüzeye yerleştir (Minecraft tarzı). */
    public void tapWorld(float ndcX, float ndcY) {
        if (driving != null) return;
        if (!castFrom(ndcX, ndcY, touchRay)) {
            if (selected() == Items.KOVA) fillWater();
            return;
        }
        if (touchRay.block == Blocks.KAPI) { toggleDoor(touchRay.x, touchRay.y, touchRay.z); return; }
        if (selectedPlaceable()) placeWith(touchRay);
        else if (selected() == Items.KOVA) fillWater();
    }

    private void placeWith(VoxelRay r) {
        int it = selected();
        if (it == Items.KOVA) { fillWater(); return; }
        if (!selectedPlaceable()) return;
        computePreview(r, true);
        if (!previewValid) {
            if (!previewReason.isEmpty()) msgOnce("place_" + previewReason, previewReason);
            sound(Sfx.ERROR, player.x, player.y, player.z);
            return;
        }
        int x = previewX, y = previewY, z = previewZ;
        if (Items.BLOCK[it] > 0) placeBlock(it, x, y, z, previewRot);
        else if (Items.KIND[it] == Items.K_WET) {
            int tier = inv.bestTier(it);
            inv.take(it, tier, 1);
            int n = drying.countAtCell(x, y, z);
            DryingSystem.Brick b = new DryingSystem.Brick();
            b.kind = it == Items.YAS_TUGLA ? DryingSystem.K_TUGLA : DryingSystem.K_KERPIC;
            b.tier = tier; b.cx = x; b.cy = y; b.cz = z; b.slot = n; b.slots = 4; b.dryness = 0.25f;
            // aynı hücredeki tuğlaları 4 yuvaya yeniden diz
            for (DryingSystem.Brick o : drying.atCell(x, y, z)) o.slots = 4;
            drying.bricks.add(b);
            player.startAction(Player.A_PLACE, 0.4f);
            sound(Sfx.BRICK_PLACE, x + 0.5f, y, z + 0.5f);
            inv.cleanHotbar();
        } else if (Items.isMold(it)) {
            MoldStation m = new MoldStation();
            m.setMold(it);
            m.x = x; m.y = y; m.z = z; m.rot = previewRot;
            clearPlants(m);
            stations.add(m);
            inv.take(it, 1, 1);
            player.startAction(Player.A_PLACE, 0.4f);
            sound(Sfx.HIT_WOOD, x + 0.5f, y, z + 0.5f);
            msg("Kalıp yere kondu. Şimdi çamur doldur.");
            collidersDirty = true;
        } else if (Items.KIND[it] == Items.K_KIT) {
            Station s = makeStationFromKit(it);
            if (s == null) return;
            s.x = x; s.y = y; s.z = z; s.rot = previewRot;
            clearPlants(s);
            stations.add(s);
            inv.take(it, 1, 1);
            inv.cleanHotbar();
            player.startAction(Player.A_HAMMER, 0.8f);
            sound(Sfx.HAMMER, x + 0.5f, y, z + 0.5f);
            parts.blockBurst(Blocks.AHSAP, s.cx(), y + 0.5f, s.cz(), true);
            msg(s.title() + " kuruldu");
            collidersDirty = true;
            questCheck();
        }
    }

    private void clearPlants(Station s) {
        for (int x = s.x; x < s.x + s.sx; x++) for (int z = s.z; z < s.z + s.sz; z++)
            for (int y = s.y; y < s.y + 3; y++) { int b = world.get(x, y, z); if (Blocks.isPlant(b)) world.set(x, y, z, Blocks.AIR, 0); }
    }

    public Station makeStationFromKit(int it) {
        switch (it) {
            case Items.KIT_FIRIN: { Kiln k = new Kiln(); k.setLevel(Kiln.L_BASIC); return k; }
            case Items.KIT_GELISMIS_FIRIN: { Kiln k = new Kiln(); k.setLevel(Kiln.L_ADVANCED); return k; }
            case Items.KIT_OTOMATIK_FIRIN: { Kiln k = new Kiln(); k.setLevel(Kiln.L_AUTO); return k; }
            case Items.KIT_ENDUSTRIYEL_FIRIN: { Kiln k = new Kiln(); k.setLevel(Kiln.L_INDUSTRIAL); return k; }
            case Items.KIT_RAF: { Rack r = new Rack(); r.setLevel(Rack.L_SMALL); return r; }
            case Items.KIT_BUYUK_RAF: { Rack r = new Rack(); r.setLevel(Rack.L_BIG); return r; }
            case Items.KIT_KAPALI_RAF: { Rack r = new Rack(); r.setLevel(Rack.L_COVERED); return r; }
            case Items.KIT_TEKNE: return new Trough();
            case Items.KIT_MIKSER: return new Mixer();
            case Items.KIT_TUGLA_MAKINESI: return new Press();
            case Items.KIT_TEZGAH: return new Bench();
            default: return null;
        }
    }

    public void placeBlock(int it, int x, int y, int z, int rot) {
        int tier = Items.QUALITY[it] ? inv.bestTier(it) : 1;
        if (tier < 0) return;
        if (!inv.take(it, tier, 1)) return;
        int block = Items.BLOCK[it];
        int m = World.META_PLACED | (Blocks.ROTATABLE[block] ? (rot & 3) : 0) | ((tier & 3) << World.META_Q_SHIFT);
        world.set(x, y, z, block, m);
        if (block == Blocks.DEPO) { crates++; stats.cratesPlaced++; }
        stats.placed++;
        player.startAction(Player.A_PLACE, 0.35f);
        player.yaw = (float) Math.atan2(x + 0.5f - player.x, z + 0.5f - player.z);
        sound(Blocks.MATERIAL[block] == Blocks.M_WOOD ? Sfx.HIT_WOOD : Sfx.BRICK_PLACE, x + 0.5f, y + 0.5f, z + 0.5f);
        parts.blockBurst(block, x + 0.5f, y + 0.1f, z + 0.5f, false);
        inv.cleanHotbar();
        // yapısal kontrol: desteksizse hemen düşer
        List<int[]> fall = integrity.recompute(x, y, z);
        if (!fall.isEmpty()) {
            collapse(fall);
            msgOnce("unsupported", "Desteksiz blok çöktü! Altına veya yanına destek koy.");
        }
        questCheck();
    }

    private void fillWater() {
        if (!nearWater) { msgOnce("nowater", "Suya yaklaş (göl, nehir veya kuyu)"); return; }
        int have = inv.total(Items.SU);
        if (have >= buckets) { msgOnce("fullbucket", "Kovaların zaten dolu"); return; }
        inv.add(Items.SU, buckets - have);
        player.startAction(Player.A_DIG, 0.6f);
        sound(Sfx.SPLASH, player.x, player.y, player.z);
        parts.waterSplash(player.x + (float) Math.sin(player.yaw), player.y + 0.3f, player.z + (float) Math.cos(player.yaw), 10);
        msg("Kova(lar) dolduruldu: " + buckets + " su");
    }

    public void toggleDoor(int x, int y, int z) {
        int m = world.getMeta(x, y, z) ^ World.META_OPEN;
        world.setMeta(x, y, z, m);
        sound(Sfx.HIT_WOOD, x + 0.5f, y + 0.5f, z + 0.5f);
    }

    // ------------------------------------------------------------------ kırma
    public void setBreakHeld(boolean b) { breakHeld = b; if (!b) breakProgress = 0; }

    public void setTouchBreak(boolean active, float ndcX, float ndcY) {
        touchBreakActive = active; touchNdcX = ndcX; touchNdcY = ndcY;
        if (!active) breakProgress = 0;
    }

    public float breakTime(int block) {
        float h = Blocks.HARDNESS[block];
        int tool = selected();
        int mat = Blocks.MATERIAL[block];
        boolean earthy = mat == Blocks.M_EARTH || mat == Blocks.M_SAND || mat == Blocks.M_CLAY;
        boolean hard = mat == Blocks.M_STONE || mat == Blocks.M_BRICK || mat == Blocks.M_CONCRETE;
        float k = 1.4f;
        if (tool == Items.KUREK) k = earthy ? (upgrades.betterShovel ? 0.16f : 0.32f) : 1.4f;
        else if (tool == Items.KAZMA) k = hard ? (upgrades.betterPick ? 0.2f : 0.38f) : (earthy ? 0.7f : 0.8f);
        else if (tool == Items.BALYOZ) k = (hard || mat == Blocks.M_WOOD || mat == Blocks.M_GLASS) ? (upgrades.heavyHammer ? 0.11f : 0.24f) : 0.9f;
        if (mat == Blocks.M_WOOD && tool == Items.KAZMA) k = 0.55f;
        if (mat == Blocks.M_PLANT || mat == Blocks.M_LEAF) k = 1f;
        return Math.max(0.08f, h * k);
    }

    private void updateBreaking(float dt) {
        boolean active = (breakHeld || touchBreakActive) && driving == null;
        if (!active) { breakX = -1; return; }
        VoxelRay r;
        if (touchBreakActive) {
            if (!castFrom(touchNdcX, touchNdcY, touchRay)) { breakProgress = 0; breakX = -1; return; }
            r = touchRay;
        } else {
            if (!aimHit) { breakProgress = 0; breakX = -1; return; }
            r = aim;
        }
        if (r.x != breakX || r.y != breakY || r.z != breakZ) { breakX = r.x; breakY = r.y; breakZ = r.z; breakProgress = 0; }
        int b = world.get(breakX, breakY, breakZ);
        if (b == Blocks.BEDROCK || b == Blocks.AIR) { breakProgress = 0; return; }
        if (!canBreak(breakX, breakY, breakZ)) return;
        float bt = breakTime(b);
        float before = breakProgress;
        breakProgress += dt / bt;
        int tool = selected();
        int anim = tool == Items.KUREK ? Player.A_DIG : (tool == Items.BALYOZ ? Player.A_HAMMER : Player.A_PICK);
        player.startAction(anim, tool == Items.BALYOZ ? 0.7f : 0.45f);
        player.yaw = (float) Math.atan2(breakX + 0.5f - player.x, breakZ + 0.5f - player.z);
        // vuruş anlarında ses ve kırıntı
        float hitEvery = Math.min(0.45f, bt / 3f);
        if ((int) (before * bt / hitEvery) != (int) (breakProgress * bt / hitEvery)) {
            sound(Sfx.hitSound(b), breakX + 0.5f, breakY + 0.5f, breakZ + 0.5f);
            parts.blockBurst(b, breakX + 0.5f, breakY + 0.7f, breakZ + 0.5f, false);
        }
        if (breakProgress >= 1f) {
            breakBlock(breakX, breakY, breakZ, true, tool == Items.BALYOZ);
            breakProgress = 0;
            breakX = -1;
        }
    }

    public boolean canBreak(int x, int y, int z) {
        int b = world.get(x, y, z);
        if (b == Blocks.BEDROCK) return false;
        boolean placed = world.isPlaced(x, y, z);
        boolean village = x >= 89 && z >= 44 && z <= 82;
        if (village && !Blocks.isPlant(b)) { msgOnce("village", "Köydeki yapılara dokunamazsın"); return false; }
        if (placed && !world.owns(x, z) && !isBlueprintCell(x, y, z)) { msgOnce("nobreak", "Bu arazi sana ait değil"); return false; }
        if (!placed && !world.owns(x, z) && Blocks.isEarthy(b) && Math.abs(x - 64) < 60) {
            // doğal kaynak toplamaya her yerde izin var (köy hariç)
            return true;
        }
        return true;
    }

    /** Bloğu kırar: eşya düşürür, efekt üretir, yapısal kontrolü tetikler. */
    public void breakBlock(int x, int y, int z, boolean byPlayer, boolean hammer) {
        int b = world.get(x, y, z);
        if (b == Blocks.AIR || b == Blocks.BEDROCK) return;
        int q = world.quality(x, y, z);
        boolean placed = world.isPlaced(x, y, z);
        world.set(x, y, z, Blocks.AIR, 0);
        if (b == Blocks.DEPO) crates = Math.max(0, crates - 1);
        parts.blockBurst(b, x + 0.5f, y + 0.5f, z + 0.5f, true);
        sound(Sfx.breakSound(b), x + 0.5f, y + 0.5f, z + 0.5f);
        int drop = Blocks.DROP[b];
        if (drop > 0) {
            boolean lost = hammer && placed && parts.rf() < 0.3f;
            if (!lost) {
                int tier = placed ? q : 1;
                if (byPlayer && inv.capacityUsed() < capacity()) {
                    inv.add(drop, tier, 1);
                    sound(Sfx.PICKUP, player.x, player.y, player.z);
                } else destruction.addPickup(drop, tier, 1, x + 0.5f, y + 0.5f, z + 0.5f);
            }
        }
        if (byPlayer) {
            stats.broken++;
            if (Blocks.isEarthy(b) && !placed) stats.dug++;
        }
        if (Blocks.isPlant(world.get(x, y + 1, z))) world.set(x, y + 1, z, Blocks.AIR, 0);
        // üstte yaş tuğla varsa düşer
        List<DryingSystem.Brick> above = drying.atCell(x, y + 1, z);
        if (!above.isEmpty()) drying.bricks.removeAll(above);
        pendingChecks.add(new int[]{x, y, z});
        if (byPlayer) questCheck();
    }

    private void processPendingChecks() {
        int n = Math.min(pendingChecks.size(), 6);
        for (int i = 0; i < n; i++) {
            int[] p = pendingChecks.remove(0);
            List<int[]> fall = integrity.recompute(p[0], p[1], p[2]);
            if (!fall.isEmpty()) collapse(fall);
        }
    }

    /** Desteksiz blokları düşen parçalara dönüştürür (zincirleme çökme). */
    private void collapse(List<int[]> fall) {
        fall.sort((a, b) -> Integer.compare(a[1], b[1]));
        int minY = fall.get(0)[1];
        for (int[] p : fall) {
            int b = world.get(p[0], p[1], p[2]);
            if (b == Blocks.AIR) continue;
            int m = world.getMeta(p[0], p[1], p[2]);
            int q = (m & World.META_Q_MASK) >> World.META_Q_SHIFT;
            world.set(p[0], p[1], p[2], Blocks.AIR, 0);
            if (b == Blocks.DEPO) crates = Math.max(0, crates - 1);
            float delay = (p[1] - minY) * 0.04f + parts.rf() * 0.08f;
            if (!destruction.addFalling(b, q, m & 3, p[0], p[1], p[2], delay)) {
                parts.blockBurst(b, p[0] + 0.5f, p[1] + 0.5f, p[2] + 0.5f, true);
                if (Blocks.DROP[b] > 0) destruction.addPickup(Blocks.DROP[b], q, 1, p[0] + 0.5f, p[1] + 0.5f, p[2] + 0.5f);
            }
            pendingChecks.add(new int[]{p[0], p[1], p[2]});
        }
        shake = Math.min(1f, shake + 0.15f + fall.size() * 0.01f);
        sound(Sfx.THUD, fall.get(0)[0] + 0.5f, fall.get(0)[1], fall.get(0)[2] + 0.5f);
    }

    @Override public void onImpact(int block, float x, float y, float z, float speed) {
        sound(speed > 6 ? Sfx.breakSound(block) : Sfx.THUD, x, y, z);
        shake = Math.min(1f, shake + speed * 0.01f);
    }

    @Override public boolean damageBlock(int x, int y, int z, float energy) {
        int b = world.get(x, y, z);
        if (b == Blocks.AIR || b == Blocks.BEDROCK) return false;
        float threshold = Blocks.HARDNESS[b] * 30000f * Items.TIER_STRENGTH[world.quality(x, y, z)];
        if (energy > threshold) { breakBlock(x, y, z, false, false); return true; }
        return false;
    }

    private void collectPickups() {
        for (int i = destruction.pickups.size() - 1; i >= 0; i--) {
            Destruction.Pickup p = destruction.pickups.get(i);
            if (p.age < 0.6f) continue;
            float d = (float) Math.sqrt((p.x - player.x) * (p.x - player.x) + (p.y - player.y - 0.8f) * (p.y - player.y - 0.8f) + (p.z - player.z) * (p.z - player.z));
            if (d < 1.7f) {
                int room = capacity() - inv.capacityUsed();
                if (room <= 0) { msgOnce("full", "Envanter dolu! Depo sandığı yap veya sat."); continue; }
                int n = Math.min(room, p.count);
                inv.add(p.item, p.tier, n);
                p.count -= n;
                sound(Sfx.PICKUP, p.x, p.y, p.z);
                if (p.count <= 0) destruction.pickups.remove(i);
            }
        }
    }

    // ------------------------------------------------------------------ istasyon yardımcıları
    public void removeStation(Station s, int returnItem) {
        stations.remove(s);
        if (returnItem > 0) inv.add(returnItem, 1);
        sound(Sfx.HIT_WOOD, s.cx(), s.y, s.cz());
        collidersDirty = true;
        if (focusStation == s) focusStation = null;
    }

    /** Kalıbı yönüne göre bir sonraki boş hücreye kaydırır. */
    public boolean shiftMold(MoldStation m) {
        int[][] dirs = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
        int[] d0 = dirs[m.rot & 3];
        int[][] tryDirs = {d0, dirs[(m.rot + 1) & 3], dirs[(m.rot + 3) & 3]};
        for (int[] d : tryDirs) {
            int nx = m.x + d[0] * m.sx, nz = m.z + d[1];
            boolean ok = true;
            for (int c = 0; c < m.sx; c++) {
                int cx = nx + c;
                if (!isFreeGround(cx, m.y, nz) || drying.countAtCell(cx, m.y, nz) > 0 || !world.owns(cx, nz)) { ok = false; break; }
            }
            // eski konum hâlâ kalıp tarafından işgal ediliyor sayılmasın
            if (ok) { m.x = nx; m.z = nz; return true; }
        }
        return false;
    }

    // ------------------------------------------------------------------ bağlam eylemleri
    public static final int CTX_STATION = 1000, CTX_COLLECT = 2001, CTX_WATER = 2002, CTX_DOOR = 2003, CTX_ENTER = 2004,
            CTX_EXIT = 2005, CTX_LOAD = 2006, CTX_UNLOAD = 2007, CTX_DIG = 2008, CTX_DELIVER = 2009, CTX_MARKET = 2010;

    public List<Station.Action> contextActions() {
        List<Station.Action> out = new ArrayList<>();
        if (driving != null) {
            out.add(new Station.Action(CTX_EXIT, "Araçtan İn", true, false));
            if (driving.type == Vehicle.EXCAVATOR) out.add(new Station.Action(CTX_DIG, "Kepçeyle Kaz", true, true));
            if (deliverable != null) out.add(new Station.Action(CTX_DELIVER, "Siparişi Teslim Et", canDeliver(deliverable), false));
            if (nearMarket) out.add(new Station.Action(CTX_MARKET, "Pazarda Sat", true, false));
            return out;
        }
        if (focusStation != null) {
            List<Station.Action> sa = new ArrayList<>();
            focusStation.actions(this, sa);
            for (Station.Action a : sa) out.add(new Station.Action(CTX_STATION + a.id, a.label, a.enabled, a.hold));
        }
        if (!focusBricks.isEmpty()) {
            int dry = 0;
            for (DryingSystem.Brick b : focusBricks) if (b.dryness >= 1) dry++;
            out.add(new Station.Action(CTX_COLLECT, dry == focusBricks.size() ? "Kuru Tuğlaları Topla" : "Tuğlaları Taşı (" + dry + "/" + focusBricks.size() + " kuru)", true, false));
        }
        if (focusVehicle != null) {
            out.add(new Station.Action(CTX_ENTER, Vehicle.NAME[focusVehicle.type] + "'e Bin", true, false));
            out.add(new Station.Action(CTX_LOAD, "Araca Yükle", inv.capacityUsed() > 0, false));
            out.add(new Station.Action(CTX_UNLOAD, "Yükü Al (" + focusVehicle.cargoCount() + ")", focusVehicle.cargoCount() > 0, false));
        }
        if (nearWater && inv.total(Items.KOVA) > 0 && inv.total(Items.SU) < buckets) out.add(new Station.Action(CTX_WATER, "Su Al", true, false));
        if (deliverable != null) out.add(new Station.Action(CTX_DELIVER, "Siparişi Teslim Et", canDeliver(deliverable), false));
        if (nearMarket) out.add(new Station.Action(CTX_MARKET, "Pazarda Sat", true, false));
        if (aimDoor) out.add(new Station.Action(CTX_DOOR, "Kapıyı Aç/Kapat", true, false));
        while (out.size() > 6) out.remove(out.size() - 1);
        return out;
    }

    public void doContext(int id) {
        if (id >= CTX_STATION && id < CTX_STATION + 1000) {
            if (focusStation != null) focusStation.perform(this, id - CTX_STATION);
            return;
        }
        switch (id) {
            case CTX_COLLECT: {
                List<DryingSystem.Brick> l = new ArrayList<>(focusBricks);
                int n = drying.collect(this, l);
                if (n > 0) {
                    player.startAction(Player.A_LIFT, 0.6f);
                    player.carrying = Math.min(6, n);
                    sound(Sfx.CARRY, player.x, player.y, player.z);
                    msg(n + " tuğla alındı");
                }
                questCheck();
                break;
            }
            case CTX_WATER: fillWater(); break;
            case CTX_DOOR: toggleDoor(aim.x, aim.y, aim.z); break;
            case CTX_ENTER:
                if (focusVehicle != null) {
                    driving = focusVehicle; player.driving = true; collidersDirty = true;
                    msg(Vehicle.NAME[driving.type] + " — joystick ile sür");
                }
                break;
            case CTX_EXIT:
                if (driving != null) {
                    Vehicle v = driving;
                    driving = null; player.driving = false;
                    float sx = (float) Math.cos(v.yaw), sz = -(float) Math.sin(v.yaw);
                    float ex = v.x + sx * (Vehicle.WIDTH[v.type] * 0.5f + 0.8f), ez = v.z + sz * (Vehicle.WIDTH[v.type] * 0.5f + 0.8f);
                    player.x = ex; player.z = ez;
                    player.y = world.topSolid(GameMath.floor(ex), GameMath.floor(ez)) + 1.05f;
                    player.vx = player.vy = player.vz = 0;
                    collidersDirty = true;
                }
                break;
            case CTX_LOAD:
                if (focusVehicle != null) {
                    int n = focusVehicle.loadFrom(inv);
                    msg(n > 0 ? n + " birim araca yüklendi" : "Araç dolu veya yüklenecek eşya yok");
                    if (n > 0) { player.startAction(Player.A_LIFT, 0.6f); sound(Sfx.CARRY, player.x, player.y, player.z); }
                }
                break;
            case CTX_UNLOAD:
                if (focusVehicle != null) {
                    int n = focusVehicle.unloadTo(inv, capacity() - inv.capacityUsed());
                    msg(n > 0 ? n + " birim yük alındı" : "Envanter dolu");
                }
                break;
            case CTX_DIG: excavate(); break;
            case CTX_DELIVER: if (deliverable != null) deliver(deliverable); break;
            case CTX_MARKET: requestMenu(MENU_SELL); break;
        }
    }

    private float digCooldown;

    private void excavate() {
        if (driving == null || driving.type != Vehicle.EXCAVATOR) return;
        if (playTime < digCooldown) return;
        digCooldown = playTime + 0.9f;
        Vehicle v = driving;
        v.armTarget = v.armTarget > 0.5f ? 0f : 1f;
        float fx = (float) Math.sin(v.yaw), fz = (float) Math.cos(v.yaw);
        int cx = GameMath.floor(v.x + fx * 2.6f), cz = GameMath.floor(v.z + fz * 2.6f);
        int got = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int x = cx + dx, z = cz + dz;
            int y = world.topSolid(x, z);
            if (y < 2) continue;
            int b = world.get(x, y, z);
            if (!Blocks.isEarthy(b) || world.isPlaced(x, y, z) || !world.owns(x, z)) continue;
            world.set(x, y, z, Blocks.AIR, 0);
            if (Blocks.isPlant(world.get(x, y + 1, z))) world.set(x, y + 1, z, Blocks.AIR, 0);
            parts.blockBurst(b, x + 0.5f, y + 0.5f, z + 0.5f, true);
            int drop = Blocks.DROP[b];
            if (v.cargoCount() < Vehicle.CAPACITY[v.type]) v.cargo[drop * 4 + 1]++;
            else destruction.addPickup(drop, 1, 1, x + 0.5f, y + 1f, z + 0.5f);
            got++;
            stats.dug++;
        }
        if (got > 0) { sound(Sfx.DIG, cx, v.y, cz); shake = Math.min(1, shake + 0.2f); questCheck(); }
        else msgOnce("excav", "Kepçe: önünde kazılabilir toprak/kum/kil yok (kendi arazinde)");
    }

    // ------------------------------------------------------------------ ekonomi
    public int nearbyCargo(int item, int minTier) {
        int n = 0;
        for (Vehicle v : vehicles) if (Math.hypot(v.x - player.x, v.z - player.z) < 10) for (int t = minTier; t < 4; t++) n += v.cargo[item * 4 + t];
        return n;
    }

    public int available(int item, int minTier) {
        int n = 0;
        if (!Items.QUALITY[item]) return inv.total(item) + nearbyCargo(item, 0);
        for (int t = minTier; t < 4; t++) n += inv.count(item, t);
        return n + nearbyCargo(item, minTier);
    }

    public boolean canDeliver(Economy.Order o) { return available(o.item, o.minTier) >= o.qty; }

    /** Tier toplamı döndürür. Önce envanterden, sonra yakındaki araçlardan alır. */
    private int takeForOrder(int item, int minTier, int qty) {
        int tierSum = 0;
        int need = qty;
        for (int t = Items.QUALITY[item] ? minTier : 0; t < 4 && need > 0; t++) {
            int k = Math.min(need, inv.counts[item * 4 + t]);
            inv.counts[item * 4 + t] -= k; need -= k; tierSum += k * t;
        }
        for (Vehicle v : vehicles) {
            if (Math.hypot(v.x - player.x, v.z - player.z) >= 10) continue;
            for (int t = Items.QUALITY[item] ? minTier : 0; t < 4 && need > 0; t++) {
                int k = Math.min(need, v.cargo[item * 4 + t]);
                v.cargo[item * 4 + t] -= k; need -= k; tierSum += k * t;
            }
        }
        inv.cleanHotbar();
        return tierSum;
    }

    public void deliver(Economy.Order o) {
        if (!canDeliver(o)) { msg("Eksik: " + o.describe()); return; }
        int tierSum = takeForOrder(o.item, o.minTier, o.qty);
        float avg = tierSum / (float) o.qty;
        float bonus = Items.QUALITY[o.item] ? 1f + Math.max(0, avg - 1f) * 0.12f : 1f;
        float now = time.day + time.time;
        float late = now > o.deadline ? 0.6f : 1f;
        int pay = Math.round(o.reward * bonus * late);
        money += pay; stats.earned += pay;
        economy.active.remove(o);
        if (o.contract) stats.contractsDone++; else stats.ordersDone++;
        msg(o.customer + ": \"Eline sağlık usta!\"  +" + pay + " ₺" + (late < 1 ? " (geç teslim)" : ""));
        sound(Sfx.COIN, player.x, player.y, player.z);
        parts.sparkle(player.x, player.y + 2, player.z, 0xffffd24a);
        questCheck();
    }

    public void acceptOffer(int idx) {
        if (idx < 0 || idx >= economy.offers.size()) return;
        if (economy.active.size() >= 4) { msg("En fazla 4 aktif sipariş alabilirsin"); return; }
        Economy.Order o = economy.offers.remove(idx);
        o.accepted = true;
        float now = time.day + time.time;
        o.deadline = now + (o.contract ? 3f : 1.5f);
        economy.active.add(o);
        msg("Sipariş kabul edildi: " + o.customer + " — " + o.describe());
        sound(Sfx.CLICK, player.x, player.y, player.z);
    }

    public void rejectOffer(int idx) { if (idx >= 0 && idx < economy.offers.size()) economy.offers.remove(idx); }

    public boolean canSellHere() { return nearMarket; }

    public void sell(int item, int tier, int n) {
        if (!canSellHere()) { msg("Satış için köydeki Pazar Tezgahına git"); return; }
        if (!Items.QUALITY[item]) tier = 1;
        int have = inv.count(item, tier);
        int fromCargo = 0;
        if (have < n) {
            for (Vehicle v : vehicles) if (Math.hypot(v.x - player.x, v.z - player.z) < 10) fromCargo += v.cargo[item * 4 + tier];
        }
        n = Math.min(n, have + fromCargo);
        if (n <= 0) return;
        int k = Math.min(n, have);
        inv.counts[item * 4 + tier] -= k;
        int rest = n - k;
        for (Vehicle v : vehicles) {
            if (rest <= 0) break;
            if (Math.hypot(v.x - player.x, v.z - player.z) >= 10) continue;
            int t = Math.min(rest, v.cargo[item * 4 + tier]);
            v.cargo[item * 4 + tier] -= t; rest -= t;
        }
        int pay = Economy.sellPrice(item, tier) * n;
        money += pay; stats.earned += pay;
        inv.cleanHotbar();
        sound(Sfx.COIN, player.x, player.y, player.z);
        msg(n + " " + Items.display(item, tier) + " satıldı  +" + pay + " ₺");
        questCheck();
    }

    public boolean shopOwned(int id) {
        switch (id) {
            case 1: return upgrades.betterShovel;
            case 2: return upgrades.betterPick;
            case 3: return upgrades.heavyHammer;
            case 4: return upgrades.bigBarrow;
            case 10: return inv.total(Items.KALIP_2) > 0 || moldPlaced(Items.KALIP_2);
            case 11: return inv.total(Items.KALIP_4) > 0 || moldPlaced(Items.KALIP_4);
            case 12: return inv.total(Items.KALIP_BUYUK) > 0 || moldPlaced(Items.KALIP_BUYUK);
            case 13: return inv.total(Items.KALIP_TAS) > 0 || moldPlaced(Items.KALIP_TAS);
            case 14: return inv.total(Items.KALIP_DEKOR) > 0 || moldPlaced(Items.KALIP_DEKOR);
            case 40: return upgrades.autoMixer;
            case 50: return upgrades.recipeMortar;
            case 51: return upgrades.recipeRoof;
            case 52: return upgrades.recipeGlass;
            case 53: return upgrades.recipeDecor;
            case 54: return upgrades.recipeColor;
            case 60: case 61: case 62: for (Vehicle v : vehicles) if (v.type == id - 60) return true; return false;
            case 70: return world.zoneOwned[1];
            case 71: return world.zoneOwned[2];
            case 72: return world.zoneOwned[3];
            default: return false;
        }
    }

    private boolean moldPlaced(int item) {
        for (Station s : stations) if (s instanceof MoldStation && ((MoldStation) s).moldItem == item) return true;
        return false;
    }

    public boolean buy(Economy.ShopItem si) {
        if (shopOwned(si.id)) { msg("Bu zaten sende var"); return false; }
        if (money < si.price) { msg("Yetersiz para"); sound(Sfx.ERROR, player.x, player.y, player.z); return false; }
        money -= si.price;
        switch (si.id) {
            case 1: upgrades.betterShovel = true; break;
            case 2: upgrades.betterPick = true; break;
            case 3: upgrades.heavyHammer = true; break;
            case 4: upgrades.bigBarrow = true; break;
            case 5: buckets++; break;
            case 10: inv.add(Items.KALIP_2, 1); break;
            case 11: inv.add(Items.KALIP_4, 1); break;
            case 12: inv.add(Items.KALIP_BUYUK, 1); break;
            case 13: inv.add(Items.KALIP_TAS, 1); break;
            case 14: inv.add(Items.KALIP_DEKOR, 1); break;
            case 20: inv.add(Items.KIT_RAF, 1); break;
            case 21: inv.add(Items.KIT_BUYUK_RAF, 1); break;
            case 22: inv.add(Items.KIT_KAPALI_RAF, 1); break;
            case 30: inv.add(Items.KIT_FIRIN, 1); break;
            case 31: inv.add(Items.KIT_GELISMIS_FIRIN, 1); upgrades.machines++; break;
            case 32: inv.add(Items.KIT_OTOMATIK_FIRIN, 1); upgrades.machines++; break;
            case 33: inv.add(Items.KIT_ENDUSTRIYEL_FIRIN, 1); upgrades.machines++; break;
            case 40: upgrades.autoMixer = true; upgrades.machines++; break;
            case 41: inv.add(Items.KIT_MIKSER, 1); upgrades.recipeConcrete = true; upgrades.machines++; break;
            case 42: inv.add(Items.KIT_TUGLA_MAKINESI, 1); upgrades.machines++; break;
            case 43: inv.add(Items.KIT_TEKNE, 1); break;
            case 44: inv.add(Items.KIT_TEZGAH, 1); break;
            case 50: upgrades.recipeMortar = true; break;
            case 51: upgrades.recipeRoof = true; break;
            case 52: upgrades.recipeGlass = true; break;
            case 53: upgrades.recipeDecor = true; break;
            case 54: upgrades.recipeColor = true; break;
            case 60: case 61: case 62: spawnVehicle(si.id - 60); break;
            case 70: world.zoneOwned[1] = true; break;
            case 71: world.zoneOwned[2] = true; break;
            case 72: world.zoneOwned[3] = true; break;
        }
        sound(Sfx.COIN, player.x, player.y, player.z);
        msg(si.name + " satın alındı" + (si.cat.equals("Araçlar") ? " — park alanında seni bekliyor" : ""));
        questCheck();
        return true;
    }

    public void spawnVehicle(int type) {
        Vehicle v = new Vehicle();
        v.type = type;
        v.x = 81.5f + vehicles.size() * 2.6f; v.z = 77.5f; v.yaw = 0;
        v.y = world.topSolid(GameMath.floor(v.x), GameMath.floor(v.z)) + 1f;
        vehicles.add(v);
        collidersDirty = true;
    }

    public boolean startCraft(int recipe, int count) {
        Bench best = null;
        float bd = 6f;
        for (Station s : stations) if (s instanceof Bench) {
            float d = (float) Math.hypot(s.cx() - player.x, s.cz() - player.z);
            if (d < bd) { bd = d; best = (Bench) s; }
        }
        if (best == null) { msg("Üretim için bir Atölye Tezgahının yanında ol"); return false; }
        if (!best.start(this, recipe, count)) { msg("Malzeme yetersiz veya tarif kilitli"); return false; }
        msg(Crafting.ALL[recipe].name + " üretimi başladı");
        return true;
    }

    // ------------------------------------------------------------------ sesler
    private void updateLoops() {
        java.util.Arrays.fill(loopVolume, 0f);
        float wind = 0.25f + Math.max(0, player.y - 22) * 0.03f + time.cloud * 0.1f;
        loopVolume[Sfx.L_WIND] = Math.min(0.7f, wind);
        loopVolume[Sfx.L_RAIN] = time.rain * 0.8f;
        for (Station s : stations) {
            float d = (float) Math.hypot(s.cx() - player.x, s.cz() - player.z);
            float v = 1f / (1f + d * d * 0.02f);
            if (s instanceof Kiln && ((Kiln) s).lit) loopVolume[Sfx.L_FIRE] = Math.max(loopVolume[Sfx.L_FIRE], v);
            boolean machine = (s instanceof Mixer && ((Mixer) s).running) || (s instanceof Press && ((Press) s).running && !((Press) s).blocked)
                    || (s instanceof Trough && ((Trough) s).autoRunning);
            if (machine) loopVolume[Sfx.L_MACHINE] = Math.max(loopVolume[Sfx.L_MACHINE], v * 0.8f);
        }
        if (driving != null) loopVolume[Sfx.L_ENGINE] = 0.35f + Math.min(0.6f, Math.abs(driving.speed) * 0.06f);
        loopVolume[Sfx.L_WATER] = nearWater ? 0.35f : 0f;
    }

    public float birdTimer = 5f;

    /** Ortam olayları (kuş sesi gibi). Görüntü iş parçacığından çağrılır. */
    public void ambient(float dt) {
        birdTimer -= dt;
        if (birdTimer <= 0) {
            birdTimer = 4f + parts.rf() * 9f;
            if (time.daylight() > 0.5f && time.rain < 0.3f) sound(Sfx.BIRD, player.x + 8, player.y + 6, player.z + 5);
        }
    }

    /** Harita için üstten renk görüntüsü. */
    public int[] mapColors() {
        int[] c = new int[World.SX * World.SZ];
        for (int z = 0; z < World.SZ; z++) for (int x = 0; x < World.SX; x++) {
            int y = world.topVisible(x, z);
            int b = world.get(x, y, z);
            int col = Blocks.COLOR[b];
            float shade = 0.75f + (y - 14) * 0.02f;
            shade = GameMath.clamp(shade, 0.5f, 1.25f);
            int r = GameMath.clamp((int) (((col >> 16) & 0xff) * shade), 0, 255);
            int g = GameMath.clamp((int) (((col >> 8) & 0xff) * shade), 0, 255);
            int bl = GameMath.clamp((int) ((col & 0xff) * shade), 0, 255);
            c[z * World.SX + x] = 0xff000000 | (r << 16) | (g << 8) | bl;
        }
        return c;
    }
}
