(function () {
"use strict";
const $ = id => document.getElementById(id);
const T = window.THREE;
const loading = $("loading");
const progressBar = $("progressBar");
const toast = $("toast");
if (!T || !T.GLTFLoader || !window.JSZip) {
    loading.textContent = "Не загрузились библиотеки 3D или ZIP. Проверь сборку APK.";
    return;
}

const LEVELS = [
    {key:"hub_world", name:"Центральный мир", match:"hub_world"},
    {key:"level_1", name:"Первая локация", match:"level_1_by_cheburek"},
    {key:"snow_valley", name:"Снежная долина", match:"snow_valley"},
    {key:"mole_mines", name:"Шахты кротов", match:"mole_mines"},
    {key:"desert", name:"Пустыня Бимотепа", match:"beemothep_desert"},
    {key:"hive", name:"Улей", match:"_hive"},
    {key:"arcade", name:"Аркада", match:"_arcade"},
    {key:"giant_house", name:"Большой дом", match:"giant_house"},
    {key:"backrooms", name:"Закулисье", match:"backrooms"},
    {key:"climb", name:"Испытание восхождением", match:"climb_challenge"},
    {key:"unknown", name:"Неизвестный мир", match:"unknown_world"},
    {key:"characters", name:"Галерея персонажей", match:"super_bear_adventure_characters"}
];

let renderer, scene, camera, clock, loader, mixer;
let worldRoot = null, worldBounds = null, player = null, playerModel = null, fallbackBear = null;
let archive = null, archiveName = "", playerEntry = null;
let availableLevels = [], currentLevelIndex = -1, itemKeyForCurrentLoad = "";
let coins = Number(localStorage.getItem("sba2_coins") || 0);
const STORY_CHAPTERS = [
    {key:"hub_world", title:"Глава 1 · Тихий звон", intro:"Праздник в центральном мире уже закончился. В старом портале вдруг звучит знакомая мелодия Кернела. Шика замечает, что спасённые медвежата слышат её во сне. Найди три первых эхо-осколка."},
    {key:"level_1", title:"Глава 2 · Город, который помнит", intro:"В старой долине жители вспоминают события, которых никогда не было. Среди знакомых улиц появились светящиеся следы. Собери осколки и выясни, кто оставил сигнал."},
    {key:"snow_valley", title:"Глава 3 · Лёд под снегом", intro:"Снежная долина хранит запись о первом сигнале. Снегопад повторяет один и тот же миг, а следы ведут к закрытой лаборатории. Шика просит проверить её находки."},
    {key:"mole_mines", title:"Глава 4 · Гул глубины", intro:"В шахтах слышен поезд, которого нет на рельсах. Кроты нашли подземную сеть старых резонаторов. Три осколка должны показать, куда уходит сигнал."},
    {key:"desert", title:"Глава 5 · Миражи Бимотепа", intro:"Пустынные руины показывают воспоминания о Кернеле. На стенах изображён не источник силы, а замок, удерживающий нечто под Ульем. Голос брата просит не открывать последнюю дверь."},
    {key:"giant_house", title:"Глава 6 · Дом отражений", intro:"В огромном доме знакомые комнаты меняются местами. Медвежата видят разные версии одного и того же дня. Собери осколки, чтобы восстановить карту старого Улья."},
    {key:"hive", title:"Глава 7 · Последний резонанс", intro:"Под тронным залом Улья скрыт Архив Эха. Фиолетовый мёд оказался следствием повреждённой системы памяти мира, а Кернел — её ключом. Последняя запись брата оставляет Баарену выбор."}
];
let activeStoryIndex = -1;
let storyProgressIndex = Math.max(0, Math.min(STORY_CHAPTERS.length - 1,
    Number(localStorage.getItem("sba2_story_index") || 0)));
let echoShards = [];
let echoesFound = 0;
let jumpsUsed = 0;

let moveX = 0, moveZ = 0, joyPointer = null, lookPointer = null;
let lastLookX = 0, lastLookY = 0, yaw = 0.18;
let verticalVelocity = 0, onGround = true, paused = false, debugMode = false;
let animationTime = 0, portalNearby = false, nearestPortal = null;
let coinItems = [], portalItems = [], portalVisuals = [], colliders = [], groundMeshes = [];
let collisionGrid = new Map(), cameraDistance = 5.7, worldSize = 90, toastTimer = 0;
let savedBearParts = {}, spawnPoint = new T.Vector3(0, 0, 7);
const cellSize = 4;
const clockRay = new T.Raycaster();
const cameraRay = new T.Raycaster();
const down = new T.Vector3(0, -1, 0);
const tempVec = new T.Vector3();
const ignoredNames = /coin|heart|teleport|portal|trigger|light|particle|water|cloud|decal|flower|text|spawn|icon|shadow/i;

function setLoading(message, amount) {
    if (!loading) return;
    loading.firstChild.nodeValue = message;
    progressBar.style.width = Math.max(0, Math.min(100, amount || 0)) + "%";
    loading.style.display = "block";
}
function hideLoading() { loading.style.display = "none"; }
function say(message) {
    toast.textContent = message;
    toast.style.opacity = "1";
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.style.opacity = "0", 2300);
}

function syncEchoHud() {
    const counter = $("echoes");
    if (counter) counter.textContent = echoesFound + "/" + (activeStoryIndex >= 0 ? 3 : 0);
    const storyButton = $("storyButton");
    if (storyButton) storyButton.textContent = activeStoryIndex >= 0 ? "СЮЖЕТ · " + (activeStoryIndex + 1) + "/7" : "СЮЖЕТ";
}
function spawnEchoShards() {
    echoShards = [];
    echoesFound = 0;
    syncEchoHud();
    if (activeStoryIndex < 0 || !worldRoot) return;
    worldRoot.updateMatrixWorld(true);
    const offsets = [[-2.6,-3.3],[2.5,-5.5],[0.2,-8.2]];
    offsets.forEach(function (offset, i) {
        const group = new T.Group();
        const crystal = new T.Mesh(
            new T.OctahedronGeometry(0.34, 0),
            new T.MeshStandardMaterial({
                color: i === 1 ? 0xb9a2ff : 0x7ce7ef,
                emissive: i === 1 ? 0x3a1c77 : 0x155d75,
                emissiveIntensity: 1.1,
                metalness: 0.24,
                roughness: 0.28
            })
        );
        crystal.scale.set(0.8, 1.25, 0.8);
        group.add(crystal);
        const halo = new T.Mesh(
            new T.TorusGeometry(0.48, 0.035, 7, 24),
            new T.MeshBasicMaterial({color:0x9befff, transparent:true, opacity:0.8})
        );
        halo.rotation.x = Math.PI / 2;
        group.add(halo);
        const worldPos = new T.Vector3(
            spawnPoint.x + offset[0],
            spawnPoint.y + 1.05,
            spawnPoint.z + offset[1]
        );
        const localPos = worldRoot.worldToLocal(worldPos.clone());
        group.position.copy(localPos);
        worldRoot.add(group);
        group.updateMatrixWorld(true);
        echoShards.push({
            node:group,
            position:group.getWorldPosition(new T.Vector3()),
            active:true,
            phase:i * 2.1
        });
    });
    syncEchoHud();
}
function collectEchoShards() {
    if (activeStoryIndex < 0) return;
    echoShards.forEach(function (shard) {
        if (!shard.active) return;
        const dx = player.position.x - shard.position.x;
        const dz = player.position.z - shard.position.z;
        const dy = player.position.y + 0.85 - shard.position.y;
        if (dx*dx + dz*dz < 2.0 && Math.abs(dy) < 1.7) {
            shard.active = false;
            if (shard.node) shard.node.visible = false;
            echoesFound++;
            syncEchoHud();
            say(echoesFound < 3 ? "Эхо-осколок найден: " + echoesFound + "/3" : "Все осколки собраны! Ищи светящийся портал.");
        }
    });
}
function animateEchoShards() {
    echoShards.forEach(function (shard) {
        if (!shard.active || !shard.node) return;
        shard.node.rotation.y += 0.018;
        shard.node.position.y += Math.sin(animationTime * 2.2 + shard.phase) * 0.0018;
    });
}
function onStoryLevelLoaded(key) {
    activeStoryIndex = STORY_CHAPTERS.findIndex(chapter => chapter.key === key);
    if (activeStoryIndex >= 0) {
        storyProgressIndex = Math.max(storyProgressIndex, activeStoryIndex);
        localStorage.setItem("sba2_story_index", String(storyProgressIndex));
        spawnEchoShards();
        const chapter = STORY_CHAPTERS[activeStoryIndex];
        $("hint").textContent = chapter.title + " · собери 3 эхо-осколка";
        const introKey = "sba2_intro_" + key;
        if (!localStorage.getItem(introKey)) {
            localStorage.setItem(introKey, "1");
            setTimeout(function () {
                if (activeStoryIndex >= 0 && STORY_CHAPTERS[activeStoryIndex].key === key) {
                    openPanel(chapter.title, chapter.intro, "НАЧАТЬ ГЛАВУ");
                }
            }, 250);
        }
    } else {
        echoShards = [];
        echoesFound = 0;
        $("hint").textContent = "Свободное исследование · выбери портал или карту";
        syncEchoHud();
    }
}
function showStoryPanel() {
    if (activeStoryIndex < 0) {
        openPanel("Эхо Ядра · кампания", "Это новая фанатская история после событий оригинала. Основные главы проходят через Центральный мир, старую долину, Снежную долину, шахты, пустыню, Большой дом и Улей. Импортируй свой ZIP с картами, чтобы начать.", "ПОНЯТНО");
        return;
    }
    const chapter = STORY_CHAPTERS[activeStoryIndex];
    const done = localStorage.getItem("sba2_campaign_complete") === "1";
    openPanel(chapter.title,
        chapter.intro + "\n\nТекущая цель: найти 3 эхо-осколка. Собрано: " + echoesFound + "/3." +
        (done ? "\n\nКампания уже завершена. Можно исследовать миры свободно." : ""),
        "ПРОДОЛЖИТЬ");
}
function finishStoryEnding(mode) {
    localStorage.setItem("sba2_campaign_complete", "1");
    localStorage.setItem("sba2_ending", mode);
    const text = mode === "restore"
        ? "Баарен восстанавливает связь Архива. Воспоминания жителей возвращаются, а последний голос брата наконец затихает. В глубине остаётся один новый сигнал — продолжение ещё впереди."
        : "Баарен запечатывает Архив. Мир больше не зависит от Кернела, но часть воспоминаний остаётся внутри. На рассвете Шика находит новую карту.";
    openPanel("Эхо Ядра · финал", text, "В ЦЕНТРАЛЬНЫЙ МИР", function () {
        const hub = availableLevels.findIndex(item => item.definition.key === "hub_world");
        if (hub >= 0) loadLevel(hub);
    }, "ОСТАТЬСЯ ЗДЕСЬ");
}

function setCoins(value) {
    coins = value;
    $("coins").textContent = String(coins);
    localStorage.setItem("sba2_coins", String(coins));
}
function makeMaterial(color, roughness) {
    return new T.MeshStandardMaterial({color:color, roughness:roughness === undefined ? 0.88 : roughness});
}
function disposeObject(root) {
    if (!root) return;
    root.traverse(function (obj) {
        if (!obj.isMesh) return;
        if (obj.geometry) obj.geometry.dispose();
        const materials = Array.isArray(obj.material) ? obj.material : [obj.material];
        materials.forEach(function (material) {
            if (!material) return;
            ["map","normalMap","roughnessMap","metalnessMap","emissiveMap","aoMap","alphaMap"].forEach(function (key) {
                if (material[key]) material[key].dispose();
            });
            material.dispose();
        });
    });
}
function clearWorld() {
    if (worldRoot) {
        scene.remove(worldRoot);
        disposeObject(worldRoot);
        worldRoot = null;
    }
    worldBounds = null;
    portalVisuals.forEach(function (obj) {
        scene.remove(obj);
        disposeObject(obj);
    });
    portalVisuals = [];
    coinItems = [];
    portalItems = [];
    colliders = [];
    groundMeshes = [];
    collisionGrid.clear();
    mixer = null;
    nearestPortal = null;
    portalNearby = false;
    $("portalLabel").style.display = "none";
    echoShards = [];
    echoesFound = 0;
    syncEchoHud();
}
function makeFallbackWorld() {
    clearWorld();
    worldRoot = new T.Group();
    worldBounds = new T.Box3(new T.Vector3(-38, -2, -38), new T.Vector3(38, 20, 38));
    scene.add(worldRoot);
    const ground = new T.Mesh(new T.PlaneGeometry(76, 76), makeMaterial(0x719b54));
    ground.rotation.x = -Math.PI / 2;
    ground.position.y = -0.02;
    worldRoot.add(ground);
    const path = new T.Mesh(new T.BoxGeometry(5.5, 0.05, 54), makeMaterial(0xd0bc82));
    path.position.set(0, 0.015, -2);
    worldRoot.add(path);
    for (let i = 0; i < 13; i++) {
        const x = ((i * 17) % 29) - 14;
        const z = -16 + ((i * 11) % 31);
        const trunk = new T.Mesh(new T.CylinderGeometry(0.13, 0.2, 1.5, 7), makeMaterial(0x765034));
        trunk.position.set(x, 0.72, z);
        worldRoot.add(trunk);
        const leaves = new T.Mesh(new T.ConeGeometry(0.95, 2.4, 8), makeMaterial(0x477b43));
        leaves.position.set(x, 2.25, z);
        worldRoot.add(leaves);
        addColliderBox(x, z, 0.48, 0.48, 0, 1.5);
    }
    for (let i = 0; i < 9; i++) {
        const z = -18 + i * 3.2;
        const coin = new T.Mesh(
            new T.CylinderGeometry(0.31, 0.31, 0.085, 18),
            new T.MeshStandardMaterial({color:0xffd34e, metalness:0.65, roughness:0.24, emissive:0x493000})
        );
        coin.rotation.x = Math.PI / 2;
        coin.position.set((i % 3 - 1) * 1.35, 1.15, z);
        worldRoot.add(coin);
        coinItems.push({node:coin, position:coin.position.clone(), active:true});
    }
    spawnPoint.set(0, 0, 8);
    addPortalAt(new T.Vector3(0, 0, -25));
    buildCollisionGrid();
    $("area").textContent = "Учебная площадка";
}
function addColliderBox(x, z, rx, rz, minY, maxY) {
    colliders.push({minX:x-rx, maxX:x+rx, minZ:z-rz, maxZ:z+rz, minY:minY, maxY:maxY});
}
function addPortalAt(position, targetIndex, source) {
    const group = new T.Group();
    const ring = new T.Mesh(
        new T.TorusGeometry(1.02, 0.085, 10, 30),
        new T.MeshStandardMaterial({color:0x5de6df, emissive:0x147a91, emissiveIntensity:1.05, metalness:0.35, roughness:0.22})
    );
    ring.position.set(position.x, position.y + 1.2, position.z);
    group.add(ring);
    const base = new T.Mesh(new T.CylinderGeometry(1.14, 1.27, 0.18, 24), makeMaterial(0x395b68, 0.45));
    base.position.set(position.x, position.y + 0.08, position.z);
    group.add(base);
    const glow = new T.PointLight(0x4fe9eb, 1.3, 5);
    glow.position.set(position.x, position.y + 1.25, position.z + 0.2);
    group.add(glow);
    group.userData.portalRing = ring;
    group.userData.baseY = position.y + 1.2;
    scene.add(group);
    portalVisuals.push(group);
    portalItems.push({position:position.clone(), visual:group,
        targetIndex:Number.isFinite(targetIndex) ? targetIndex : -1, source:source || null});
}
function createBearFallback() {
    const root = new T.Group();
    const fur = makeMaterial(0x96603d);
    const cream = makeMaterial(0xe6c6a0);
    const dark = makeMaterial(0x171717);
    const body = new T.Mesh(new T.SphereGeometry(0.46, 16, 12), fur);
    body.position.y = 0.82;
    root.add(body);
    const head = new T.Mesh(new T.SphereGeometry(0.38, 16, 12), fur);
    head.position.set(0, 1.38, -0.06);
    root.add(head);
    [-0.26, 0.26].forEach(function (x) {
        const ear = new T.Mesh(new T.SphereGeometry(0.14, 10, 8), fur);
        ear.position.set(x, 1.66, -0.05);
        root.add(ear);
    });
    const muzzle = new T.Mesh(new T.SphereGeometry(0.17, 12, 8), cream);
    muzzle.scale.set(1.05, 0.7, 0.85);
    muzzle.position.set(0, 1.29, -0.36);
    root.add(muzzle);
    const nose = new T.Mesh(new T.SphereGeometry(0.065, 8, 6), dark);
    nose.position.set(0, 1.34, -0.51);
    root.add(nose);
    [-0.12, 0.12].forEach(function (x) {
        const eye = new T.Mesh(new T.SphereGeometry(0.035, 8, 6), dark);
        eye.position.set(x, 1.47, -0.385);
        root.add(eye);
    });
    const arms = [];
    [-1, 1].forEach(function (side) {
        const arm = new T.Mesh(new T.SphereGeometry(0.19, 12, 9), fur);
        arm.scale.set(0.78, 1.65, 0.82);
        arm.position.set(side * 0.48, 0.93, -0.02);
        arm.rotation.z = side * -0.12;
        root.add(arm);
        arms.push(arm);
    });
    const legs = [];
    [-1, 1].forEach(function (side) {
        const leg = new T.Mesh(new T.SphereGeometry(0.2, 12, 9), fur);
        leg.scale.set(0.88, 1.28, 0.9);
        leg.position.set(side * 0.22, 0.29, 0.02);
        root.add(leg);
        legs.push(leg);
    });
    root.userData.arms = arms;
    root.userData.legs = legs;
    return root;
}
function attachPlayer(model) {
    if (playerModel) {
        player.remove(playerModel);
        if (fallbackBear) disposeObject(fallbackBear);
    }
    playerModel = model;
    fallbackBear = null;
    savedBearParts = {};
    model.updateMatrixWorld(true);
    const bounds = new T.Box3().setFromObject(model);
    const size = bounds.getSize(new T.Vector3());
    const height = Math.max(0.01, size.y);
    model.scale.setScalar(1.55 / height);
    model.updateMatrixWorld(true);
    const fitted = new T.Box3().setFromObject(model);
    model.position.y -= fitted.min.y;
    model.userData.baseY = model.position.y;
    model.rotation.y = Math.PI;
    model.traverse(function (obj) { if (obj.isMesh) { obj.frustumCulled = true; obj.castShadow = false; obj.receiveShadow = true; } });
    ["arm_l_4","arm_r_10","leg_l_18","leg_r_22"].forEach(function (name) {
        const part = model.getObjectByName(name);
        if (part) savedBearParts[name] = {node:part, x:part.rotation.x, z:part.rotation.z};
    });
    player.add(model);
}
function restoreFallbackBear() {
    const bear = createBearFallback();
    playerModel = bear;
    fallbackBear = bear;
    player.add(bear);
}
function findEntryByMatch(entries, match) {
    const lower = match.toLowerCase();
    return entries.find(function (entry) {
        return !entry.dir && entry.name.toLowerCase().endsWith(".glb")
            && entry.name.toLowerCase().indexOf(lower) !== -1;
    }) || null;
}
function parseGlb(buffer) {
    return new Promise(function (resolve, reject) {
        loader.parse(buffer, "", resolve, reject);
    });
}
async function loadPlayerFromArchive() {
    if (!playerEntry || !archive) return false;
    try {
        setLoading("Загружаю модель медведя…", 22);
        const buffer = await archive.file(playerEntry.name).async("arraybuffer");
        const gltf = await parseGlb(buffer);
        attachPlayer(gltf.scene);
        return true;
    } catch (error) {
        console.error(error);
        say("Модель медведя не загрузилась — оставлена тестовая модель");
        return false;
    }
}
async function importArchive(fileOrBlob, name) {
    paused = true;
    setLoading("Открываю ZIP с 3D-моделями…", 3);
    try {
        archive = await window.JSZip.loadAsync(fileOrBlob, {
            checkCRC32:false,
            createFolders:false
        });
        archiveName = name || "sba_models.zip";
        const entries = Object.keys(archive.files).map(function (key) {
            return {name:key, dir:archive.files[key].dir};
        });
        playerEntry = findEntryByMatch(entries, "12.x.x_model_by_chebureksba");
        availableLevels = [];
        LEVELS.forEach(function (level, index) {
            const entry = findEntryByMatch(entries, level.match);
            if (entry) availableLevels.push({definition:level, entry:entry, index:index});
        });
        if (!availableLevels.length) throw new Error("В ZIP не найдены GLB-карты SBA");
        const select = $("locationSelect");
        select.innerHTML = "";
        availableLevels.forEach(function (item, index) {
            const option = document.createElement("option");
            option.value = String(index);
            option.textContent = item.definition.name;
            select.appendChild(option);
        });
        if (playerEntry) await loadPlayerFromArchive();
        else say("Архив без отдельной модели медведя — используется тестовая");
        setLoading("Загружаю первую 3D-локацию…", 38);
        await loadLevel(0);
        paused = false;
        hideLoading();
        say("ZIP подключён: " + availableLevels.length + " локаций");
    } catch (error) {
        console.error(error);
        paused = false;
        setLoading("Не удалось открыть ZIP. Выбери исходный архив SBA.", 0);
        say(error && error.message ? error.message : "Ошибка импорта ZIP");
    }
}
async function loadSavedArchive() {
    if (archive) return;
    try {
        const response = await fetch("https://appassets.androidplatform.net/archive.zip", {cache:"no-store"});
        if (!response.ok) return;
        const blob = await response.blob();
        if (blob.size > 0) await importArchive(blob, "Сохранённый архив");
    } catch (error) {
        console.warn("Saved archive is not available", error);
    }
}
window.loadSavedArchive = loadSavedArchive;

function questHint(key) {
    const hints = {
        hub_world:"Сюжет: исследуй центральный мир и найди телепорт",
        level_1:"Задача: исследуй долину, собирай монеты и найди выход",
        snow_valley:"Задача: пройди снежную долину и найди выход",
        mole_mines:"Задача: исследуй шахты и доберись до телепорта",
        desert:"Задача: исследуй пустыню, храмы и песчаные проходы",
        hive:"Задача: найди путь через улей",
        arcade:"Задача: исследуй аркаду и гоночные трассы",
        giant_house:"Задача: исследуй большой дом и его тайные комнаты",
        backrooms:"Задача: найди выход из Закулисья",
        climb:"Задача: доберись до вершины испытания",
        unknown:"Задача: исследуй неизвестный мир",
        characters:"Галерея моделей персонажей из твоего архива"
    };
    return hints[key] || "Исследуй локацию · собирай монеты · ищи порталы";
}

async function loadLevel(index) {
    if (!availableLevels.length || !availableLevels[index]) return;
    const item = availableLevels[index];
    paused = true;
    setLoading("Загружаю: " + item.definition.name + "…", 45);
    try {
        const buffer = await archive.file(item.entry.name).async("arraybuffer");
        const gltf = await parseGlb(buffer);
        clearWorld();

        const content = gltf.scene;
        content.updateMatrixWorld(true);
        const originalBounds = new T.Box3().setFromObject(content);
        if (originalBounds.isEmpty()) throw new Error("Пустая GLB-сцена");
        const originalSize = originalBounds.getSize(new T.Vector3());
        const originalCenter = originalBounds.getCenter(new T.Vector3());
        // Map exports have different spans. Normalize each original scene into a
        // consistent third-person play space; the bear uses its own 1.55 m scale.
        const scale = Math.min(1, 48 / Math.max(originalSize.x, originalSize.z, 1));

        worldRoot = new T.Group();
        worldRoot.scale.setScalar(scale);
        worldRoot.position.set(-originalCenter.x * scale, 0, -originalCenter.z * scale);
        worldRoot.add(content);
        scene.add(worldRoot);
        scene.updateMatrixWorld(true);
        worldRoot.updateMatrixWorld(true);
        const fittedBounds = new T.Box3().setFromObject(worldRoot);
        const fittedSize = fittedBounds.getSize(new T.Vector3());
        worldSize = Math.max(fittedSize.x, fittedSize.z, 40);
        worldBounds = fittedBounds.clone();

        if (item.definition.key === "characters") {
            const galleryFloor = new T.Mesh(
                new T.PlaneGeometry(Math.max(28, fittedSize.x + 5), Math.max(44, fittedSize.z + 5)),
                new T.MeshStandardMaterial({color:0x667b78, roughness:0.96, side:T.DoubleSide})
            );
            galleryFloor.rotation.x = -Math.PI / 2;
            galleryFloor.position.set(0, fittedBounds.min.y, 0);
            worldRoot.add(galleryFloor);
            groundMeshes.push(galleryFloor);
            worldBounds.expandByObject(galleryFloor);
            spawnPoint.set(0, fittedBounds.min.y, -Math.max(3, fittedSize.z * 0.34));
        }

        if (gltf.animations && gltf.animations.length) {
            mixer = new T.AnimationMixer(content);
            gltf.animations.forEach(function (clip) {
                mixer.clipAction(clip).play();
            });
        }

        itemKeyForCurrentLoad = item.definition.key;
        collectWorldObjects(content);
        buildCollisionGrid();
        chooseSpawn(content);
        currentLevelIndex = index;
        $("locationSelect").value = String(index);
        $("area").textContent = item.definition.name;
        $("hint").textContent = questHint(item.definition.key);
        player.position.copy(spawnPoint);
        verticalVelocity = 0;
        onGround = true;
        yaw = 0.18;
        renderer.setClearColor(0x8cc7dc, 1);
        scene.background = new T.Color(0x8cc7dc);
        scene.fog = new T.Fog(0x8cc7dc, 20, 72);
        hideLoading();
        paused = false;
        say("Локация загружена: " + item.definition.name);
        onStoryLevelLoaded(item.definition.key);
    } catch (error) {
        console.error(error);
        paused = false;
        setLoading("Карта не загрузилась. Выбери другую локацию.", 0);
        say("Ошибка загрузки 3D-карты");
    }
}

function portalTargetKey(name, portalIndex, sourceKey) {
    const n = (name || "").toLowerCase();
    if (sourceKey === "characters") return null;
    if (sourceKey === "hub_world") {
        const hubLinks = {
            "teleporter":"level_1",
            "teleporter_1":"snow_valley",
            "teleporter_2":"mole_mines",
            "teleporter_3":"desert",
            "teleporter__1_":"hive",
            "teleporter_4":"arcade",
            "teleporter__1__1":"giant_house",
            "teleporter_5":"backrooms",
            "green_screen_teleporter":"unknown",
            "hive_ravine_teleporter":"hive"
        };
        return hubLinks[n] || null;
    }
    if (/teleport|portal|exit|cave_exit|temple_exit|astral_dunes_exit/.test(n)) {
        return "hub_world";
    }
    return null;
}

function collectWorldObjects(content) {
    const candidateCoins = [];
    const candidatePortals = [];
    const spawnCandidates = [];
    const mapBounds = new T.Box3().setFromObject(worldRoot);
    const mapSize = mapBounds.getSize(new T.Vector3());

    function isCoinInstance(name) {
        return /^(?:coin(?!s)(?:__|_|\s*\(|$)|cage_coin(?:__|_|$))/i.test(name || "");
    }
    function isPortalName(name) {
        const value = (name || "").toLowerCase();
        if (value === "teleport") return false;
        return /^(teleporter(?:[_a-z0-9]+)?|green_screen_teleporter|hive_ravine_teleporter|exit_teleporter(?:_\d+)?|astral_dunes_exit|temple_exit|cave_exit|portal)$/i.test(value)
            && !/exit_light|exit_wall|exit_trigger|tunnel_darkness|jump_pad/i.test(value);
    }

    content.traverse(function (obj) {
        const rawName = obj.name || "";
        if (isCoinInstance(rawName)) {
            const parentName = obj.parent ? (obj.parent.name || "") : "";
            if (!isCoinInstance(parentName)) candidateCoins.push(obj);
        }
        if (isPortalName(rawName)) {
            const parentName = obj.parent ? (obj.parent.name || "") : "";
            if (!isPortalName(parentName)) candidatePortals.push(obj);
        }
        if (/^(spawn_pos|spawn_platform|pressure_start|player_pos|player|start_room|start_platform)(?:__?\d+|_\d+)?_?$/i.test(rawName)) {
            spawnCandidates.push(obj);
        }
    });

    if (itemKeyForCurrentLoad !== "characters") candidateCoins.forEach(function (obj) {
        const box = new T.Box3().setFromObject(obj);
        if (box.isEmpty()) return;
        const position = box.getCenter(new T.Vector3());
        if (!Number.isFinite(position.x) || !Number.isFinite(position.z)) return;
        coinItems.push({node:obj, position:position, active:true, baseRotation:obj.rotation ? obj.rotation.y : 0});
    });

    if (itemKeyForCurrentLoad !== "characters") {
        candidatePortals.slice(0, 24).forEach(function (obj, portalIndex) {
            const box = new T.Box3().setFromObject(obj);
            const position = box.isEmpty() ? obj.getWorldPosition(new T.Vector3()) : box.getCenter(new T.Vector3());
            const targetKey = portalTargetKey(obj.name || "", portalIndex, itemKeyForCurrentLoad);
            const targetIndex = targetKey ? availableLevels.findIndex(x => x.definition.key === targetKey) : -1;
            addPortalAt(position, targetIndex, obj);
        });
    }

    if (spawnCandidates.length) {
        const priority = function (obj) {
            const n = (obj.name || "").toLowerCase();
            if (itemKeyForCurrentLoad === "hub_world" && /^player_pos$/.test(n)) return 0;
            if (/^pressure_start$/.test(n)) return 0;
            if (itemKeyForCurrentLoad === "mole_mines" && /^player$/.test(n)) return 0;
            if (itemKeyForCurrentLoad === "hive" && /^start_platform$/.test(n)) return 0;
            if (/^spawn_pos$/.test(n)) return 1;
            if (/^spawn_platform/.test(n)) return 1;
            if (/^player_pos$/.test(n)) return 2;
            if (/^start_platform/.test(n)) return 2;
            if (/^start_room$/.test(n)) return 3;
            if (/^player$/.test(n)) return 4;
            return 20;
        };
        spawnCandidates.sort((a,b) => priority(a)-priority(b));
        const chosen = spawnCandidates[0];
        const box = new T.Box3().setFromObject(chosen);
        spawnPoint.copy(box.isEmpty() ? chosen.getWorldPosition(new T.Vector3()) : box.getCenter(new T.Vector3()));
        if (chosen.isMesh && box.getSize(new T.Vector3()).length() > 5) {
            spawnPoint.copy(chosen.getWorldPosition(new T.Vector3()));
        }
    } else if (itemKeyForCurrentLoad !== "characters") {
        spawnPoint.set(0, 0, 0);
    }

    if (!portalItems.length) {
        const portalPosition = new T.Vector3(spawnPoint.x, spawnPoint.y, spawnPoint.z - 12);
        addPortalAt(portalPosition, -1, null);
    }

    if (!coinItems.length && itemKeyForCurrentLoad !== "characters") {
        for (let i = 0; i < 8; i++) {
            const coin = new T.Mesh(
                new T.CylinderGeometry(0.27, 0.27, 0.075, 16),
                new T.MeshStandardMaterial({color:0xffd24b, metalness:0.7, roughness:0.23, emissive:0x3f2900})
            );
            coin.rotation.x = Math.PI / 2;
            coin.position.set(spawnPoint.x + ((i % 3) - 1) * 1.5, spawnPoint.y + 1.2, spawnPoint.z - 4 - i * 2.0);
            worldRoot.add(coin);
            coinItems.push({node:coin, position:coin.position.clone(), active:true, baseRotation:0});
        }
    }

    worldRoot.traverse(function (obj) {
        if (!obj.isMesh || !obj.geometry) return;
        const name = (obj.name || "");
        if (ignoredNames.test(name)) return;
        const box = new T.Box3().setFromObject(obj);
        if (box.isEmpty()) return;
        const size = box.getSize(new T.Vector3());
        const broadWall = (size.x > 13 && size.z < 1.8) || (size.z > 13 && size.x < 1.8);
        if (size.y < 0.28 || size.y > 30 || ((size.x > 13 || size.z > 13) && !broadWall)) return;
        if (size.x < 0.08 || size.z < 0.08) return;
        if (box.max.y < mapBounds.min.y - 2 || box.min.y > mapBounds.max.y + 2) return;
        const center = box.getCenter(new T.Vector3());
        colliders.push({
            minX:box.min.x, maxX:box.max.x,
            minZ:box.min.z, maxZ:box.max.z,
            minY:box.min.y, maxY:box.max.y,
            cx:center.x, cz:center.z
        });
    });

    worldRoot.traverse(function (obj) {
        if (!obj.isMesh || !obj.geometry) return;
        const name = (obj.name || "").toLowerCase();
        const box = new T.Box3().setFromObject(obj);
        if (box.isEmpty()) return;
        const size = box.getSize(new T.Vector3());
        const looksLikeFloor = /ground|terrain|floor|grass|sand|snow|road|path|platform|land|bridge|walkway|island/i.test(name);
        if ((looksLikeFloor && size.x > 1 && size.z > 1 && size.y < 3.0)
                || (size.x > 4 && size.z > 4 && size.y < 0.55)) {
            groundMeshes.push(obj);
        }
    });

    if (!groundMeshes.length && itemKeyForCurrentLoad !== "characters") {
        const fallbackFloor = new T.Mesh(
            new T.PlaneGeometry(Math.max(22, mapSize.x + 2), Math.max(22, mapSize.z + 2)),
            new T.MeshStandardMaterial({color:0x72885d, roughness:1, side:T.DoubleSide})
        );
        fallbackFloor.rotation.x = -Math.PI / 2;
        fallbackFloor.position.set(0, mapBounds.min.y, 0);
        worldRoot.add(fallbackFloor);
        groundMeshes.push(fallbackFloor);
        worldBounds.expandByObject(fallbackFloor);
    }
}
function chooseSpawn(content) {
    if (!Number.isFinite(spawnPoint.x) || !Number.isFinite(spawnPoint.y) || !Number.isFinite(spawnPoint.z)) {
        spawnPoint.set(0, 0, 0);
    }
    if (groundMeshes.length) {
        const ray = new T.Raycaster();
        ray.set(new T.Vector3(spawnPoint.x, spawnPoint.y + 8, spawnPoint.z), down);
        const hits = ray.intersectObjects(groundMeshes, false);
        if (hits.length && hits[0].point.y <= spawnPoint.y + 8) spawnPoint.y = hits[0].point.y;
    }
}
function buildCollisionGrid() {
    collisionGrid.clear();
    colliders.forEach(function (box) {
        const minCellX = Math.floor(box.minX / cellSize);
        const maxCellX = Math.floor(box.maxX / cellSize);
        const minCellZ = Math.floor(box.minZ / cellSize);
        const maxCellZ = Math.floor(box.maxZ / cellSize);
        if ((maxCellX-minCellX+1)*(maxCellZ-minCellZ+1) > 240) return;
        for (let x = minCellX; x <= maxCellX; x++) {
            for (let z = minCellZ; z <= maxCellZ; z++) {
                const key = x + "," + z;
                if (!collisionGrid.has(key)) collisionGrid.set(key, []);
                collisionGrid.get(key).push(box);
            }
        }
    });
}
function collidesAt(x, z, y) {
    if (worldBounds && (x < worldBounds.min.x + 0.25 || x > worldBounds.max.x - 0.25
            || z < worldBounds.min.z + 0.25 || z > worldBounds.max.z - 0.25)) return true;
    const minCellX = Math.floor((x - 0.48) / cellSize);
    const maxCellX = Math.floor((x + 0.48) / cellSize);
    const minCellZ = Math.floor((z - 0.48) / cellSize);
    const maxCellZ = Math.floor((z + 0.48) / cellSize);
    for (let cx = minCellX; cx <= maxCellX; cx++) {
        for (let cz = minCellZ; cz <= maxCellZ; cz++) {
            const list = collisionGrid.get(cx + "," + cz);
            if (!list) continue;
            for (let i = 0; i < list.length; i++) {
                const b = list[i];
                if (y + 1.4 < b.minY || y > b.maxY - 0.08) continue;
                if (x + 0.43 > b.minX && x - 0.43 < b.maxX
                        && z + 0.43 > b.minZ && z - 0.43 < b.maxZ) return true;
            }
        }
    }
    return false;
}
function sampleGround(x, z) {
    if (!worldRoot || !groundMeshes.length) return null;
    clockRay.set(new T.Vector3(x, player.position.y + 4.5, z), down);
    const hits = clockRay.intersectObjects(groundMeshes, false);
    if (!hits.length) return null;
    for (let i = 0; i < hits.length; i++) {
        const y = hits[i].point.y;
        if (y <= player.position.y + 0.9 && y >= player.position.y - 5.5) return y;
    }
    return null;
}
function jump() {
    if (paused || (!onGround && jumpsUsed >= 2)) return;
    jumpsUsed++;
    verticalVelocity = jumpsUsed === 1 ? 6.4 : 5.7;
    onGround = false;
}
function collectCoins() {
    coinItems.forEach(function (coin) {
        if (!coin.active) return;
        const dx = player.position.x - coin.position.x;
        const dz = player.position.z - coin.position.z;
        const dy = player.position.y + 0.85 - coin.position.y;
        if (dx*dx + dz*dz < 1.55 && Math.abs(dy) < 1.8) {
            coin.active = false;
            if (coin.node) coin.node.visible = false;
            setCoins(coins + 1);
        }
    });
}
function checkPortalProximity() {
    nearestPortal = null;
    let best = 9999;
    portalItems.forEach(function (portal) {
        const dx = player.position.x - portal.position.x;
        const dz = player.position.z - portal.position.z;
        const dy = Math.abs(player.position.y - portal.position.y);
        const d = Math.sqrt(dx*dx + dz*dz);
        if (dy < 3.2 && d < best) { best = d; nearestPortal = portal; }
    });
    portalNearby = best < 3.1;
    $("portalLabel").style.display = portalNearby ? "block" : "none";
    if (portalNearby && nearestPortal && nearestPortal.targetIndex >= 0) {
        $("portalLabel").textContent = "ПОРТАЛ · " + availableLevels[nearestPortal.targetIndex].definition.name;
    } else {
        $("portalLabel").textContent = "ПОРТАЛ РЯДОМ · НАЖМИ «ПОРТАЛ»";
    }
    $("interact").style.opacity = portalNearby ? "1" : "0.66";
}
function interactPortal() {
    if (!portalNearby || currentLevelIndex < 0 || !availableLevels.length) {
        say("Найди светящийся портал на карте");
        return;
    }
    if (activeStoryIndex >= 0) {
        if (echoesFound < 3) {
            say("Сначала собери все эхо-осколки: " + echoesFound + "/3");
            return;
        }
        if (activeStoryIndex < STORY_CHAPTERS.length - 1) {
            const nextChapter = STORY_CHAPTERS[activeStoryIndex + 1];
            const nextStoryLevel = availableLevels.findIndex(item => item.definition.key === nextChapter.key);
            if (nextStoryLevel >= 0) {
                openPanel("Глава завершена", "Три эхо-осколка соединились. Запись восстановлена. Впереди: " + nextChapter.title + ".", "ПРОДОЛЖИТЬ", function () {
                    $("locationSelect").value = String(nextStoryLevel);
                    loadLevel(nextStoryLevel);
                }, "ПОКА ОСТАТЬСЯ");
                return;
            }
        } else {
            if (localStorage.getItem("sba2_campaign_complete") !== "1") {
                openPanel("Последний резонанс", "Архив Эха открыт. Голос брата предлагает восстановить связь, но Шика предупреждает: можно навсегда запечатать систему. Как поступить?", "ВОССТАНОВИТЬ СВЯЗЬ", function () {
                    finishStoryEnding("restore");
                }, "ЗАПЕЧАТАТЬ ЯДРО", function () {
                    finishStoryEnding("seal");
                });
            } else {
                say("Финал уже пройден. Исследуй миры и секретные зоны.");
            }
            return;
        }
    }
    const linked = nearestPortal && Number.isFinite(nearestPortal.targetIndex) ? nearestPortal.targetIndex : -1;
    const next = linked >= 0 ? linked : (currentLevelIndex + 1) % availableLevels.length;
    $("locationSelect").value = String(next);
    loadLevel(next);
}
function update(dt) {
    if (mixer) mixer.update(dt);
    animationTime += dt;
    let x = moveX, z = moveZ;
    const length = Math.hypot(x, z);
    if (length > 1) { x /= length; z /= length; }
    const speed = 5.2;
    const stepX = x * speed * dt;
    const stepZ = z * speed * dt;
    const nextX = player.position.x + Math.cos(yaw) * stepX + Math.sin(yaw) * stepZ;
    const nextZ = player.position.z - Math.sin(yaw) * stepX + Math.cos(yaw) * stepZ;
    if (!collidesAt(nextX, player.position.z, player.position.y)) player.position.x = nextX;
    if (!collidesAt(player.position.x, nextZ, player.position.y)) player.position.z = nextZ;

    const floor = sampleGround(player.position.x, player.position.z);
    if (floor === null) {
        if (onGround) { onGround = false; verticalVelocity = Math.min(verticalVelocity, 0); }
    } else if (onGround && floor <= player.position.y + 0.75 && floor >= player.position.y - 1.35) {
        player.position.y = floor;
    }

    if (!onGround) {
        verticalVelocity -= 15.5 * dt;
        player.position.y += verticalVelocity * dt;
        const landing = sampleGround(player.position.x, player.position.z);
        if (landing !== null && verticalVelocity <= 0 && player.position.y <= landing + 0.16
                && player.position.y >= landing - 1.8) {
            player.position.y = landing;
            verticalVelocity = 0;
            onGround = true;
            jumpsUsed = 0;
        }
    }

    if (player.position.y < spawnPoint.y - 28 || !Number.isFinite(player.position.y)
            || (worldBounds && (player.position.x < worldBounds.min.x - 12 || player.position.x > worldBounds.max.x + 12
            || player.position.z < worldBounds.min.z - 12 || player.position.z > worldBounds.max.z + 12))) {
        player.position.copy(spawnPoint);
        verticalVelocity = 0;
        onGround = true;
        jumpsUsed = 0;
        say("Возврат к точке появления");
    }

    const walking = Math.abs(x) + Math.abs(z) > 0.12;
    if (walking) {
        const desired = Math.atan2(x, -z) + yaw;
        player.rotation.y += Math.atan2(Math.sin(desired-player.rotation.y), Math.cos(desired-player.rotation.y)) * Math.min(1, dt*10);
    }
    if (playerModel && fallbackBear) {
        const swing = walking ? Math.sin(animationTime * 10) * 0.55 : Math.sin(animationTime * 2) * 0.04;
        fallbackBear.userData.arms.forEach((part, i) => { part.rotation.x = i === 0 ? swing : -swing; });
        fallbackBear.userData.legs.forEach((part, i) => { part.rotation.x = i === 0 ? -swing : swing; });
    } else {
        const swing = walking ? Math.sin(animationTime * 10) * 0.36 : 0;
        Object.keys(savedBearParts).forEach(function (name) {
            const part = savedBearParts[name];
            const arm = name.indexOf("arm") === 0;
            const sign = (name.indexOf("_r_") !== -1) ? -1 : 1;
            part.node.rotation.x = part.x + swing * sign * (arm ? 1 : -1);
        });
        if (playerModel) {
            const baseY = Number.isFinite(playerModel.userData.baseY) ? playerModel.userData.baseY : 0;
            playerModel.position.y = baseY + (walking ? Math.abs(Math.sin(animationTime * 10)) * 0.045
                    : Math.sin(animationTime * 2) * 0.01);
            playerModel.rotation.z = walking ? Math.sin(animationTime * 10) * 0.025 : 0;
        }
    }
    collectCoins();
    collectEchoShards();
    animateEchoShards();
    coinItems.forEach(function (coin) {
        if (coin.active && coin.node && coin.node.rotation) coin.node.rotation.y = coin.baseRotation + animationTime * 1.35;
    });
    checkPortalProximity();
    portalVisuals.forEach(function (group) {
        const ring = group.userData.portalRing;
        if (ring) ring.rotation.z = Math.sin(animationTime * 1.2) * 0.08;
        group.position.y = Math.sin(animationTime * 2.1) * 0.055;
    });
}

function updateCamera(dt) {
    const targetX = player.position.x + Math.sin(yaw) * cameraDistance;
    const targetZ = player.position.z + Math.cos(yaw) * cameraDistance;
    let targetY = player.position.y + 2.7;
    let distance = cameraDistance;
    const midX = (player.position.x + targetX) * 0.5;
    const midZ = (player.position.z + targetZ) * 0.5;
    if (collidesAt(midX, midZ, player.position.y + 1.4)) distance = 3.8;
    const px = player.position.x + Math.sin(yaw) * distance;
    const pz = player.position.z + Math.cos(yaw) * distance;
    camera.position.lerp(new T.Vector3(px, targetY, pz), Math.min(1, dt*6));
    camera.lookAt(player.position.x, player.position.y + 1.02, player.position.z);
}
function resize() {
    if (!renderer) return;
    const width = Math.max(1, window.innerWidth);
    const height = Math.max(1, window.innerHeight);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.0));
    renderer.setSize(width, height, false);
}
function loop() {
    requestAnimationFrame(loop);
    const dt = Math.min(0.04, clock.getDelta());
    if (!paused) {
        update(dt);
        updateCamera(dt);
    }
    renderer.render(scene, camera);
}
function openPanel(title, text, primaryText, primaryAction, secondaryText, secondaryAction) {
    $("panelTitle").textContent = title;
    $("panelText").textContent = text;
    $("panelPrimary").textContent = primaryText || "ПРОДОЛЖИТЬ";
    $("panelSecondary").textContent = secondaryText || "ЗАКРЫТЬ";
    $("panel").style.display = "flex";
    paused = true;
    $("panelPrimary").onclick = function () {
        $("panel").style.display = "none";
        paused = false;
        if (primaryAction) primaryAction();
    };
    $("panelSecondary").onclick = function () {
        $("panel").style.display = "none";
        paused = false;
        if (secondaryAction) secondaryAction();
    };
}
function setDebug() {
    debugMode = !debugMode;
    $("settingsButton").textContent = debugMode ? "МОД-РЕЖИМ: ВКЛ" : "МОД-РЕЖИМ";
    say(debugMode ? "Отладка включена: коллизии и порталы можно проверять в коде" : "Отладка выключена");
}
function setupControls() {
    const joy = $("joystick");
    const stick = $("stick");
    function stickMove(event) {
        const rect = joy.getBoundingClientRect();
        const centerX = rect.left + rect.width / 2;
        const centerY = rect.top + rect.height / 2;
        const limit = rect.width * 0.32;
        let dx = event.clientX - centerX;
        let dy = event.clientY - centerY;
        const length = Math.hypot(dx, dy);
        if (length > limit) { dx = dx / length * limit; dy = dy / length * limit; }
        stick.style.transform = "translate(" + dx + "px," + dy + "px)";
        moveX = dx / limit;
        moveZ = dy / limit;
    }
    joy.addEventListener("pointerdown", function (event) {
        joyPointer = event.pointerId;
        joy.setPointerCapture(event.pointerId);
        stickMove(event);
        event.preventDefault();
    });
    joy.addEventListener("pointermove", function (event) {
        if (joyPointer === event.pointerId) stickMove(event);
    });
    function releaseJoy(event) {
        if (joyPointer !== event.pointerId) return;
        joyPointer = null;
        moveX = moveZ = 0;
        stick.style.transform = "translate(0,0)";
    }
    joy.addEventListener("pointerup", releaseJoy);
    joy.addEventListener("pointercancel", releaseJoy);

    $("game").addEventListener("pointerdown", function (event) {
        if (event.clientX < window.innerWidth * 0.38) return;
        lookPointer = event.pointerId;
        lastLookX = event.clientX;
        lastLookY = event.clientY;
        $("game").setPointerCapture(event.pointerId);
    });
    $("game").addEventListener("pointermove", function (event) {
        if (lookPointer !== event.pointerId || paused) return;
        const dx = event.clientX - lastLookX;
        const dy = event.clientY - lastLookY;
        yaw -= dx * 0.006;
        cameraDistance = Math.max(3.2, Math.min(8.5, cameraDistance + dy * 0.012));
        lastLookX = event.clientX;
        lastLookY = event.clientY;
    });
    ["pointerup","pointercancel"].forEach(function (type) {
        $("game").addEventListener(type, function (event) {
            if (lookPointer === event.pointerId) lookPointer = null;
        });
    });
    $("jump").addEventListener("pointerdown", function (event) { event.preventDefault(); jump(); });
    $("interact").addEventListener("pointerdown", function (event) { event.preventDefault(); interactPortal(); });
    $("importButton").addEventListener("click", function () { $("fileInput").click(); });
    $("settingsButton").addEventListener("click", setDebug);
    if ($("storyButton")) $("storyButton").addEventListener("click", showStoryPanel);
    $("locationSelect").addEventListener("change", function () {
        const value = Number($("locationSelect").value);
        if (Number.isFinite(value) && value >= 0) loadLevel(value);
    });
    $("fileInput").addEventListener("change", async function (event) {
        const files = Array.from(event.target.files || []);
        event.target.value = "";
        if (!files.length) return;
        const zip = files.find(file => file.name.toLowerCase().endsWith(".zip"));
        if (zip) {
            await importArchive(zip, zip.name);
            return;
        }
        await importStandaloneGlbs(files);
    });
}
async function importStandaloneGlbs(files) {
    const bear = files.find(file => /bear|player|12\.x\.x_model/i.test(file.name));
    const map = files.find(file => file.name.toLowerCase().endsWith(".glb") && file !== bear);
    if (bear) {
        try {
            const gltf = await parseGlb(await bear.arrayBuffer());
            attachPlayer(gltf.scene);
            say("Модель персонажа загружена");
        } catch (error) {
            say("Не удалось загрузить модель персонажа");
        }
    }
    if (map) {
        try {
            const gltf = await parseGlb(await map.arrayBuffer());
            clearWorld();
            const content = gltf.scene;
            content.updateMatrixWorld(true);
            const bounds = new T.Box3().setFromObject(content);
            const size = bounds.getSize(new T.Vector3());
            const center = bounds.getCenter(new T.Vector3());
            const scale = 1;
            worldRoot = new T.Group();
            worldRoot.scale.setScalar(scale);
            worldRoot.position.set(-center.x, 0, -center.z);
            worldRoot.add(content);
            scene.add(worldRoot);
            scene.updateMatrixWorld(true);
            worldBounds = new T.Box3().setFromObject(worldRoot);
            collectWorldObjects(content);
            buildCollisionGrid();
            itemKeyForCurrentLoad = "custom";
            player.position.copy(spawnPoint);
            $("area").textContent = map.name.replace(/\.glb$/i, "");
            say("GLB-карта загружена");
        } catch (error) {
            say("Не удалось загрузить GLB-карту");
        }
    }
}
function setup() {
    try {
        renderer = new T.WebGLRenderer({canvas:$("game"), antialias:false, alpha:false, powerPreference:"high-performance"});
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.0));
        renderer.setSize(window.innerWidth, window.innerHeight, false);
        renderer.outputEncoding = T.sRGBEncoding;
        renderer.shadowMap.enabled = false;
        scene = new T.Scene();
        scene.background = new T.Color(0x8cc7dc);
        scene.fog = new T.Fog(0x8cc7dc, 18, 68);
        camera = new T.PerspectiveCamera(60, window.innerWidth/window.innerHeight, 0.08, 100);
        camera.position.set(0, 4, 8);
        scene.add(new T.HemisphereLight(0xeaf7ff, 0x66714d, 1.35));
        const sun = new T.DirectionalLight(0xfff0d7, 1.05);
        sun.position.set(-8, 18, 11);
        scene.add(sun);
        const fill = new T.DirectionalLight(0xa6d7ef, 0.35);
        fill.position.set(8, 8, -9);
        scene.add(fill);
        loader = new T.GLTFLoader();
        player = new T.Group();
        scene.add(player);
        restoreFallbackBear();
        player.position.copy(spawnPoint);
        clock = new T.Clock();
        setCoins(coins);
        makeFallbackWorld();
        setupControls();
        window.addEventListener("resize", resize, {passive:true});
        hideLoading();
        say("Игровая площадка готова. Подключи архив с картами.");
        requestAnimationFrame(loop);
    } catch (error) {
        console.error(error);
        setLoading("Не удалось запустить 3D-графику на устройстве.", 0);
    }
}
window.addEventListener("error", function (event) {
    console.error(event.error || event.message);
});
setup();

})();
