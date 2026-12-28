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
    {key:"level_1", name:"Первая долина", match:"level_1_by_cheburek"},
    {key:"snow_valley", name:"Снежная долина", match:"snow_valley"},
    {key:"observatory", name:"Обсерватория семи звёзд", match:"sba2_seven_stars_observatory"},
    {key:"mole_mines", name:"Шахты кротов", match:"mole_mines"},
    {key:"root_city", name:"Затерянный город под корнями", match:"sba2_rootbound_lost_city"},
    {key:"desert", name:"Пустыня Бимотепа", match:"beemothep_desert"},
    {key:"zero_lab", name:"Лаборатория нулевого света", match:"sba2_zero_light_laboratory"},
    {key:"giant_house", name:"Большой дом", match:"giant_house"},
    {key:"hive", name:"Улей", match:"_hive"},
    {key:"drowned_archive", name:"Затонувший Архив", match:"sba2_drowned_archive"},
    {key:"sky_islands", name:"Осколки Неба", match:"sba2_shattered_sky_islands"},
    {key:"arcade", name:"Аркада", match:"_arcade"},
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
    {key:"hub_world", title:"Глава 1 · Тихий звон", intro:"Праздник в Центральном мире прерывается тремя нотами старого портала. Шика замечает, что спасённые медвежата видят один и тот же сон. Найди первые три эхо-осколка и выясни, откуда пришёл сигнал."},
    {key:"level_1", title:"Глава 2 · Город, который помнит", intro:"Знакомые жители помнят события, которых не было. На старых улицах появляются светящиеся следы, а возле черепашьего домика найден знак семи звёзд. Собери осколки и найди путь к снежному перевалу."},
    {key:"snow_valley", title:"Глава 3 · Лёд под снегом", intro:"Снежная долина зациклилась на одном и том же мгновении. В шахтёрском туннеле обнаружена старая канатная дорога, ведущая к заброшенной обсерватории."},
    {key:"observatory", title:"Глава 4 · Обсерватория семи звёзд", intro:"На вершине горы телескоп показывает не звёзды, а карту подземных корней. Семь механизмов повторяют мелодию Кернела. Когда последний механизм оживает, открывается вход в забытые шахты."},
    {key:"mole_mines", title:"Глава 5 · Гул глубины", intro:"Кроты нашли резонатор, который передаёт сигнал через камень. За обрушенным тоннелем скрывается древний город, построенный внутри гигантского дерева."},
    {key:"root_city", title:"Глава 6 · Город под корнями", intro:"Хранители корневого города рассказывают, что Архив Эха существовал задолго до Улья. Один из корней ведёт к механизму, спрятанному под пустыней Бимотепа."},
    {key:"desert", title:"Глава 7 · Миражи Бимотепа", intro:"В пустыне открывается древний лифт. Фрески показывают, что Кернел был ключом к системе памяти, а не первопричиной фиолетового мёда. Лифт опускается в лабораторию нулевого света."},
    {key:"zero_lab", title:"Глава 8 · Лаборатория нулевого света", intro:"В лаборатории обнаружены записи брата Баарена. Он пытался остановить сбой Архива, но оставил последнюю часть кода в Большом доме."},
    {key:"giant_house", title:"Глава 9 · Дом отражений", intro:"Комнаты Большого дома показывают разные версии одного дня. В старой игрушке найден план Улья, а на обороте — отметка о тайном проходе под тронным залом."},
    {key:"hive", title:"Глава 10 · Последний резонанс", intro:"Под Ульем обнаружен проход, о котором не знала даже Королева пчёл. За ним лежит затонувшая библиотека, где хранятся воспоминания всего королевства."},
    {key:"drowned_archive", title:"Глава 11 · Затонувший Архив", intro:"В глубине Архива Баарен встречает фиолетовое эхо своего брата. Последняя запись объясняет, почему система памяти сломалась. Теперь предстоит решить: восстановить связь или запечатать ядро."}
];
let activeStoryIndex = -1;
let storyProgressIndex = Math.max(0, Math.min(STORY_CHAPTERS.length - 1,
    Number(localStorage.getItem("sba2_story_index") || 0)));
let echoShards = [];
let echoesFound = 0;
let jumpsUsed = 0;
let waterZones = [], climbZones = [];
let wallContactTimer = 0, lastBPress = 0, bHoldStart = 0, bHeld = false, aHeld = false;
let actionMode = "", actionTimer = 0, longJumpTimer = 0, diveTimer = 0, stompActive = false;
let brotherEcho = null, brotherNearby = false;
let skinIndex = Math.max(0, Math.min(4, Number(localStorage.getItem("sba2_skin") || 0)));
let saveSlotIndex = Math.max(0, Math.min(2, Number(localStorage.getItem("sba2_active_slot") || 0)));
let cameraSensitivity = 0.006, lastCameraTap = 0, challengeStartedAt = 0;
let impactEffect = null;
let cutsceneState = null;

let moveX = 0, moveZ = 0, joyPointer = null, lookPointer = null;
let lastLookX = 0, lastLookY = 0, yaw = 0.18;
let verticalVelocity = 0, onGround = true, paused = false, debugMode = false;
let animationTime = 0, portalNearby = false, nearestPortal = null;
let coinItems = [], portalItems = [], portalVisuals = [], colliders = [], groundMeshes = [];
let collisionGrid = new Map(), cameraDistance = 8.2, worldSize = 110, toastTimer = 0;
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
    if (storyButton) storyButton.textContent = activeStoryIndex >= 0 ? "СЮЖЕТ · " + (activeStoryIndex + 1) + "/11" : "СЮЖЕТ";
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
        saveProgress();
        spawnEchoShards();
        const chapter = STORY_CHAPTERS[activeStoryIndex];
        $("hint").textContent = chapter.title + " · собери 3 эхо-осколка";
        spawnBrotherEcho();
        const introKey = "sba2_intro_" + key;
        if (!localStorage.getItem(introKey)) {
            localStorage.setItem(introKey, "1");
            setTimeout(function () {
                if (activeStoryIndex >= 0 && STORY_CHAPTERS[activeStoryIndex].key === key) {
                    openPanel(chapter.title, chapter.intro, "НАЧАТЬ ГЛАВУ", function () { startChapterCutscene(key); });
                }
            }, 250);
        }
    } else {
        echoShards = [];
        echoesFound = 0;
        $("hint").textContent = "Свободное исследование · выбери портал или карту";
        if (itemKeyForCurrentLoad === "arcade" || itemKeyForCurrentLoad === "climb") challengeStartedAt = performance.now();
        syncEchoHud();
    }
}

const CHAPTER_CINEMATICS = {
    hub_world: "Баарен замечает, как старый портал вспыхивает тремя нотами.",
    level_1: "На знакомой улице появляются чужие воспоминания.",
    snow_valley: "Лёд замирает, словно время остановилось.",
    observatory: "Телескоп поворачивается к звёздной карте под землёй.",
    mole_mines: "Резонатор отвечает гулом из глубины шахты.",
    root_city: "Древние корни начинают светиться в ответ на присутствие Баарена.",
    desert: "Фреска открывает скрытый лифт под песком.",
    zero_lab: "Реактор загорается, и на экране появляется запись брата.",
    giant_house: "Игрушка раскрывает план тайного прохода.",
    hive: "Под тронным залом открывается забытая дверь.",
    drowned_archive: "В глубине воды появляется фиолетовое эхо брата."
};
function startChapterCutscene(key) {
    if (!playerModel || !Object.keys(savedBearParts).length) return;
    const storageKey = "sba2_cutscene_" + key;
    if (localStorage.getItem(storageKey) === "1") return;
    localStorage.setItem(storageKey, "1");
    const parts = {};
    Object.keys(savedBearParts).forEach(function (name) {
        const node = savedBearParts[name].node;
        parts[name] = {x:node.rotation.x, y:node.rotation.y, z:node.rotation.z};
    });
    cutsceneState = {
        key:key, elapsed:0, duration:3.6,
        playerPosition:player.position.clone(),
        playerYaw:player.rotation.y,
        modelRotation:playerModel.rotation.clone(),
        modelPosition:playerModel.position.clone(),
        parts:parts
    };
    paused = true;
    const caption = $("cinematicCaption");
    if (caption) {
        caption.textContent = CHAPTER_CINEMATICS[key] || "Баарен осматривает новую область.";
        caption.style.display = "block";
    }
}
function updateChapterCutscene(dt) {
    if (!cutsceneState) return;
    const state = cutsceneState;
    state.elapsed = Math.min(state.duration, state.elapsed + dt);
    const t = state.elapsed / state.duration;
    const pulse = Math.sin(Math.PI * t);
    const ease = t * t * (3 - 2 * t);
    player.position.copy(state.playerPosition);
    player.rotation.y = state.playerYaw + pulse * 0.38;
    if (playerModel) {
        playerModel.rotation.x = state.modelRotation.x - pulse * 0.12;
        playerModel.rotation.y = state.modelRotation.y;
        playerModel.rotation.z = state.modelRotation.z + pulse * 0.025;
        Object.keys(state.parts).forEach(function (name) {
            const saved = state.parts[name], part = savedBearParts[name];
            if (!part || !part.node) return;
            part.node.rotation.set(saved.x, saved.y, saved.z);
            if (name.indexOf("arm") === 0) {
                part.node.rotation.x = saved.x - pulse * 0.7;
                part.node.rotation.z = saved.z + (name === "arm_l_4" ? pulse * 0.22 : -pulse * 0.22);
            } else if (name === "head_14") {
                part.node.rotation.x = saved.x - pulse * 0.14;
            } else if (name.indexOf("leg") === 0) {
                part.node.rotation.x = saved.x + pulse * 0.12;
            }
        });
    }
    const cameraYaw = yaw + 0.45 - ease * 0.16;
    const distance = Math.max(4.2, cameraDistance - pulse * 2.0);
    const desiredCamera = new T.Vector3(
        player.position.x + Math.sin(cameraYaw) * distance,
        player.position.y + 1.75 + pulse * 0.2,
        player.position.z + Math.cos(cameraYaw) * distance
    );
    camera.position.lerp(desiredCamera, 0.16);
    camera.lookAt(player.position.x, player.position.y + 0.62, player.position.z);
    if (state.elapsed >= state.duration) {
        player.position.copy(state.playerPosition);
        player.rotation.y = state.playerYaw;
        if (playerModel) {
            playerModel.rotation.copy(state.modelRotation);
            playerModel.position.copy(state.modelPosition);
        }
        Object.keys(state.parts).forEach(function (name) {
            const saved = state.parts[name], part = savedBearParts[name];
            if (part && part.node) part.node.rotation.set(saved.x, saved.y, saved.z);
        });
        cutsceneState = null;
        const caption = $("cinematicCaption");
        if (caption) caption.style.display = "none";
        paused = false;
        say("Сцена завершена · исследуй локацию");
    }
}

function showStoryPanel() {
    if (activeStoryIndex < 0) {
        openPanel("Эхо Ядра · кампания", "Это новая фанатская история после событий оригинала. Путь проходит через знакомые регионы и пять новых миров: Обсерваторию, город под корнями, лабораторию, Затонувший Архив и небесные острова. Импортируй объединённый набор карт и собирай по три эхо-осколка в каждой сюжетной главе.", "ПОНЯТНО");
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
    saveProgress();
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
    saveProgress();
}

const SKIN_TINTS = [0xffffff, 0x9bd5ff, 0xc49aff, 0xffd36b, 0x9fe2b5];
let playerBaseMaterials = [];
function saveProgress() {
    try {
        const data = {
            coins:coins,
            storyIndex:storyProgressIndex,
            campaignComplete:localStorage.getItem("sba2_campaign_complete") === "1",
            ending:localStorage.getItem("sba2_ending") || "",
            skinIndex:skinIndex
        };
        localStorage.setItem("sba2_slot_" + saveSlotIndex, JSON.stringify(data));
        localStorage.setItem("sba2_active_slot", String(saveSlotIndex));
    } catch (e) { console.warn("Save slot could not be written", e); }
}
function switchSaveSlot() {
    saveProgress();
    saveSlotIndex = (saveSlotIndex + 1) % 3;
    let data = null;
    try { data = JSON.parse(localStorage.getItem("sba2_slot_" + saveSlotIndex) || "null"); } catch (e) {}
    if (data) {
        coins = Number(data.coins) || 0;
        storyProgressIndex = Math.max(0, Math.min(STORY_CHAPTERS.length - 1, Number(data.storyIndex) || 0));
        skinIndex = Math.max(0, Math.min(4, Number(data.skinIndex) || 0));
        localStorage.setItem("sba2_coins", String(coins));
        localStorage.setItem("sba2_story_index", String(storyProgressIndex));
        localStorage.setItem("sba2_campaign_complete", data.campaignComplete ? "1" : "0");
        localStorage.setItem("sba2_ending", data.ending || "");
        applySkin();
    } else {
        coins = 0;
        storyProgressIndex = 0;
        localStorage.setItem("sba2_coins", "0");
        localStorage.setItem("sba2_story_index", "0");
        localStorage.setItem("sba2_campaign_complete", "0");
        localStorage.removeItem("sba2_ending");
    }
    $("coins").textContent = String(coins);
    localStorage.setItem("sba2_active_slot", String(saveSlotIndex));
    say("Выбран слот сохранения " + (saveSlotIndex + 1) + " из 3");
}
function applySkin() {
    const tint = new T.Color(SKIN_TINTS[skinIndex]);
    playerBaseMaterials.forEach(function (item) {
        if (!item.material || !item.baseColor) return;
        item.material.color.copy(item.baseColor).multiply(tint);
    });
    localStorage.setItem("sba2_skin", String(skinIndex));
    if ($("skinButton")) $("skinButton").textContent = ["КОСТЮМ: ОРИГИНАЛ","КОСТЮМ: ЛЁД","КОСТЮМ: ЭХО","КОСТЮМ: ЗОЛОТО","КОСТЮМ: ЛЕС"][skinIndex];
}
function cycleSkin() {
    skinIndex = (skinIndex + 1) % SKIN_TINTS.length;
    applySkin();
    saveProgress();
    say("Новый цвет костюма выбран");
}
function openSettingsPanel() {
    openPanel(
        "СОХРАНЕНИЕ И НАСТРОЙКИ",
        "Слот: " + (saveSlotIndex + 1) + "/3. Чувствительность камеры: " + cameraSensitivity.toFixed(3) +
        ". Управление: слева джойстик, справа A — прыжок, B — действие. Двойной тап по правой части экрана возвращает камеру за спину.",
        "СМЕНИТЬ СЛОТ",
        switchSaveSlot,
        "ЧУВСТВИТЕЛЬНОСТЬ КАМЕРЫ",
        function () {
            cameraSensitivity = cameraSensitivity >= 0.009 ? 0.004 : cameraSensitivity + 0.001;
            say("Чувствительность камеры: " + cameraSensitivity.toFixed(3));
        }
    );
}
function spawnBrotherEcho() {
    if (brotherEcho) { scene.remove(brotherEcho); brotherEcho = null; }
    brotherNearby = false;
    if (itemKeyForCurrentLoad !== "drowned_archive") return;
    const source = playerModel || fallbackBear;
    if (!source) return;
    const group = new T.Group();
    const clone = source.clone(true);
    clone.traverse(function (obj) {
        if (!obj.isMesh || !obj.material) return;
        if (Array.isArray(obj.material)) {
            obj.material = obj.material.map(m => {
                const c = m.clone();
                if (c.color) c.color.setHex(0x8150be);
                if (c.emissive) c.emissive.setHex(0x230b39);
                return c;
            });
        } else {
            obj.material = obj.material.clone();
            if (obj.material.color) obj.material.color.setHex(0x8150be);
            if (obj.material.emissive) obj.material.emissive.setHex(0x230b39);
        }
    });
    group.add(clone);
    group.position.set(spawnPoint.x + 5.2, spawnPoint.y, spawnPoint.z - 3.5);
    group.userData.baseY = group.position.y;
    scene.add(group);
    brotherEcho = group;
}
function updateBrotherEcho() {
    if (!brotherEcho) { brotherNearby = false; return; }
    brotherEcho.position.y = brotherEcho.userData.baseY + Math.sin(animationTime * 2.0) * 0.08;
    brotherEcho.rotation.y = Math.sin(animationTime * 0.7) * 0.15;
    const dx = player.position.x - brotherEcho.position.x;
    const dz = player.position.z - brotherEcho.position.z;
    brotherNearby = dx*dx + dz*dz < 11.5 && Math.abs(player.position.y - brotherEcho.position.y) < 3.0;
}
function speakToBrother() {
    openPanel(
        "БРАТ БААРЕНА · ЭХО",
        "«Я не создавал Кернел. Я пытался удержать память мира, когда Архив начал разрушаться. Прости, что оставил тебе только предупреждение. Решение теперь за тобой».",
        "Я ВЫСЛУШАЛ",
        null,
        "ЗАПИСЬ В ЖУРНАЛ",
        function () { localStorage.setItem("sba2_brother_record", "1"); say("Запись брата добавлена в журнал"); }
    );
}
function makeImpactEffect() {
    if (!scene || !player) return;
    if (impactEffect) { scene.remove(impactEffect); impactEffect = null; }
    const ring = new T.Mesh(
        new T.TorusGeometry(0.65, 0.055, 7, 24),
        new T.MeshBasicMaterial({color:0x9aeaf0, transparent:true, opacity:0.9})
    );
    ring.rotation.x = Math.PI / 2;
    ring.position.set(player.position.x, player.position.y + 0.08, player.position.z);
    scene.add(ring);
    impactEffect = ring;
}
function isPlayerInWater() {
    return waterZones.some(function (zone) {
        return player.position.x >= zone.min.x && player.position.x <= zone.max.x
            && player.position.z >= zone.min.z && player.position.z <= zone.max.z
            && player.position.y < zone.max.y + 1.25 && player.position.y > zone.min.y - 1.1;
    });
}
function startBAction() {
    if (paused) return;
    bHeld = true;
    bHoldStart = performance.now();
    lastBPress = bHoldStart;
}
function endBAction() {
    if (!bHeld) return;
    bHeld = false;
    if (paused) return;
    if (portalNearby && onGround) { interactPortal(); return; }
    if (brotherNearby && onGround) { speakToBrother(); return; }
    if (!onGround) {
        if (!stompActive) {
            actionMode = "dive";
            actionTimer = 0.52;
            diveTimer = 0.52;
            verticalVelocity = Math.min(verticalVelocity, -2.4);
        }
        return;
    }
    actionMode = "punch";
    actionTimer = 0.3;
    makeImpactEffect();
}
function saveChallengeTime() {
    if (!challengeStartedAt) return;
    const seconds = (performance.now() - challengeStartedAt) / 1000;
    challengeStartedAt = 0;
    const key = "sba2_best_" + itemKeyForCurrentLoad;
    const previous = Number(localStorage.getItem(key) || 0);
    if (!previous || seconds < previous) {
        localStorage.setItem(key, seconds.toFixed(2));
        say("Новый рекорд испытания: " + seconds.toFixed(2) + " сек.");
    } else say("Время испытания: " + seconds.toFixed(2) + " сек.");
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
    waterZones = [];
    climbZones = [];
    if (brotherEcho) { scene.remove(brotherEcho); brotherEcho = null; }
    brotherNearby = false;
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
    // Reuse portal art already present in the GLB instead of drawing a second
    // oversized ring on top of it.
    if (source) {
        let baseNode = null;
        if (typeof source.traverse === "function") {
            source.traverse(function (obj) {
                if (!baseNode && /portal_base_art/i.test(obj.name || "")) baseNode = obj;
            });
        }
        const box = new T.Box3().setFromObject(baseNode || source);
        const point = position.clone();
        if (!box.isEmpty()) {
            const center = box.getCenter(new T.Vector3());
            point.set(center.x, box.max.y, center.z);
        }
        portalItems.push({position:point, visual:null,
            targetIndex:Number.isFinite(targetIndex) ? targetIndex : -1, source:source});
        return;
    }
    // A small fallback marker is only needed for external maps without portal artwork.
    const group = new T.Group();
    const ring = new T.Mesh(
        new T.TorusGeometry(0.52, 0.045, 8, 24),
        new T.MeshStandardMaterial({color:0x70deda, emissive:0x14586a, emissiveIntensity:0.55, metalness:0.2, roughness:0.35})
    );
    ring.position.set(position.x, position.y + 0.62, position.z);
    group.add(ring);
    const base = new T.Mesh(new T.CylinderGeometry(0.62, 0.68, 0.1, 20), makeMaterial(0x395b68, 0.5));
    base.position.set(position.x, position.y + 0.05, position.z);
    group.add(base);
    group.userData.portalRing = ring;
    group.userData.baseY = position.y + 0.62;
    scene.add(group);
    portalVisuals.push(group);
    portalItems.push({position:position.clone(), visual:group,
        targetIndex:Number.isFinite(targetIndex) ? targetIndex : -1, source:null});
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
    playerBaseMaterials = [];
    model.traverse(function (obj) {
        if (!obj.isMesh || !obj.material) return;
        if (Array.isArray(obj.material)) {
            obj.material = obj.material.map(function (material) {
                const clone = material.clone();
                playerBaseMaterials.push({material:clone, baseColor:clone.color ? clone.color.clone() : new T.Color(0xffffff)});
                return clone;
            });
        } else {
            obj.material = obj.material.clone();
            playerBaseMaterials.push({material:obj.material, baseColor:obj.material.color ? obj.material.color.clone() : new T.Color(0xffffff)});
        }
    });
    model.updateMatrixWorld(true);
    const bounds = new T.Box3().setFromObject(model);
    const size = bounds.getSize(new T.Vector3());
    const height = Math.max(0.01, size.y);
    model.scale.setScalar(0.95 / height);
    model.updateMatrixWorld(true);
    const fitted = new T.Box3().setFromObject(model);
    model.position.y -= fitted.min.y;
    model.userData.baseY = model.position.y;
    model.rotation.y = Math.PI;
    model.traverse(function (obj) { if (obj.isMesh) { obj.frustumCulled = true; obj.castShadow = false; obj.receiveShadow = true; } });
    ["arm_l_4","arm_r_10","leg_l_18","leg_r_22","head_14","foot_l_26","foot_r_27"].forEach(function (name) {
        const part = model.getObjectByName(name);
        if (part) savedBearParts[name] = {node:part, x:part.rotation.x, z:part.rotation.z};
    });
    player.add(model);
    applySkin();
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
    window.sba2ArchiveLoading = true;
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
        window.sba2ArchiveLoading = false;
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
        window.sba2ArchiveLoading = false;
        paused = false;
        setLoading("Не удалось открыть ZIP. Проверь архив или выбери другой.", 0);
        $("importButton").style.display = "inline-block";
        say(error && error.message ? error.message : "Ошибка импорта ZIP");
    }
}
async function loadSavedArchive() {
    if (archive || window.sba2ArchiveLoading) return;
    window.sba2ArchiveLoading = true;
    try {
        const response = await fetch("https://appassets.androidplatform.net/archive.zip", {cache:"no-store"});
        if (!response.ok) throw new Error("HTTP " + response.status);
        const blob = await response.blob();
        if (!blob.size) throw new Error("Пустой архив карт");
        window.sba2ArchiveLoading = false;
        await importArchive(blob, "Встроенные оригинальные карты");
    } catch (error) {
        window.sba2ArchiveLoading = false;
        console.warn("Bundled archive is not available", error);
        setLoading("Не удалось автоматически открыть карты. Нажми «ИМПОРТ КАРТ» и выбери ZIP.", 0);
        $("importButton").style.display = "inline-block";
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
        // Give imported scenes more breathing room in the camera view.
        const scale = Math.min(1, 66 / Math.max(originalSize.x, originalSize.z, 1));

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
        scene.fog = new T.Fog(0x8cc7dc, 28, 125);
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
        const looksLikeFloor = /ground|terrain|floor|grass|sand|snow|road|path|platform|land|bridge|walkway|island|stairs|steps/i.test(name);
        if ((looksLikeFloor && size.x > 0.8 && size.z > 0.8 && size.y < 8.0)
                || (size.x > 3.5 && size.z > 3.5 && size.y < 0.8)) {
            const mats = Array.isArray(obj.material) ? obj.material : [obj.material];
            mats.forEach(function (mat) {
                if (mat && "side" in mat) { mat.side = T.DoubleSide; mat.needsUpdate = true; }
            });
            groundMeshes.push(obj);
        }
    });

    worldRoot.traverse(function (obj) {
        if (!obj.isMesh || !obj.geometry) return;
        const name = (obj.name || "").toLowerCase();
        const box = new T.Box3().setFromObject(obj);
        if (box.isEmpty()) return;
        if (/water|river|pool|lake|underwater/i.test(name)) waterZones.push({min:box.min.clone(),max:box.max.clone()});
        if (/climbable|vine|ladder|rope|climb_surface/i.test(name)) climbZones.push({min:box.min.clone(),max:box.max.clone()});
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
function findGroundAt(x, z, referenceY, maxDrop) {
    if (!groundMeshes.length) return null;
    clockRay.set(new T.Vector3(x, referenceY + 10, z), down);
    clockRay.near = 0;
    clockRay.far = maxDrop + 10;
    const hits = clockRay.intersectObjects(groundMeshes, false);
    let best = null, bestDelta = Infinity;
    for (let i = 0; i < hits.length; i++) {
        const y = hits[i].point.y;
        if (y > referenceY + 1.5 || y < referenceY - maxDrop) continue;
        const delta = Math.abs(y - referenceY);
        if (delta < bestDelta) { best = hits[i]; bestDelta = delta; }
    }
    return best ? best.point.y : null;
}
function chooseSpawn(content) {
    if (!Number.isFinite(spawnPoint.x) || !Number.isFinite(spawnPoint.y) || !Number.isFinite(spawnPoint.z)) {
        spawnPoint.set(0, 0, 0);
    }
    const original = spawnPoint.clone();
    const floor = findGroundAt(spawnPoint.x, spawnPoint.z, spawnPoint.y, 24);
    if (floor !== null) { spawnPoint.y = floor; return; }
    const offsets = [
        [1.5,0],[-1.5,0],[0,1.5],[0,-1.5],
        [3,0],[-3,0],[0,3],[0,-3],
        [3,3],[-3,3],[3,-3],[-3,-3],
        [5,0],[-5,0],[0,5],[0,-5]
    ];
    let nearest = null, nearestScore = Infinity;
    offsets.forEach(function (offset) {
        const y = findGroundAt(original.x + offset[0], original.z + offset[1], original.y, 24);
        if (y === null) return;
        const score = Math.hypot(offset[0], offset[1]) + Math.abs(y - original.y) * 0.15;
        if (score < nearestScore) {
            nearestScore = score;
            nearest = {x:original.x + offset[0], z:original.z + offset[1], y:y};
        }
    });
    if (nearest) spawnPoint.set(nearest.x, nearest.y, nearest.z);
    else {
        const rescue = new T.Mesh(new T.PlaneGeometry(10, 10),
            new T.MeshBasicMaterial({color:0xffffff, transparent:true, opacity:0, depthWrite:false, side:T.DoubleSide}));
        rescue.rotation.x = -Math.PI / 2;
        rescue.position.set(spawnPoint.x, spawnPoint.y - 0.02, spawnPoint.z);
        worldRoot.add(rescue);
        groundMeshes.push(rescue);
        spawnPoint.y = rescue.position.y;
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
                if (y + 0.95 < b.minY || y > b.maxY - 0.08) continue;
                if (x + 0.29 > b.minX && x - 0.29 < b.maxX
                        && z + 0.29 > b.minZ && z - 0.29 < b.maxZ) return true;
            }
        }
    }
    return false;
}
function sampleGround(x, z) {
    if (!worldRoot || !groundMeshes.length) return null;
    clockRay.set(new T.Vector3(x, player.position.y + 2.8, z), down);
    clockRay.near = 0;
    clockRay.far = 7.5;
    const hits = clockRay.intersectObjects(groundMeshes, false);
    for (let i = 0; i < hits.length; i++) {
        const y = hits[i].point.y;
        if (y <= player.position.y + 0.32 && y >= player.position.y - 4.6) return y;
    }
    return null;
}
function jump() {
    if (paused || cutsceneState) return;
    const now = performance.now();
    const moving = Math.hypot(moveX, moveZ) > 0.18;
    if (isPlayerInWater()) {
        verticalVelocity = 2.8;
        onGround = false;
        actionMode = "swim";
        actionTimer = 0.25;
        return;
    }
    if (onGround) {
        const longJump = (now - lastBPress < 360) && moving;
        jumpsUsed = 1;
        verticalVelocity = longJump ? 4.25 : 4.8;
        longJumpTimer = longJump ? 0.78 : 0;
        actionMode = longJump ? "longjump" : "jump";
        actionTimer = 0.3;
        onGround = false;
        return;
    }
    if (wallContactTimer > 0) {
        verticalVelocity = 5.15;
        player.position.x -= Math.cos(yaw) * 1.15;
        player.position.z += Math.sin(yaw) * 1.15;
        jumpsUsed = Math.min(2, jumpsUsed + 1);
        wallContactTimer = 0;
        actionMode = "walljump";
        actionTimer = 0.42;
        return;
    }
    if (jumpsUsed < 2) {
        jumpsUsed++;
        verticalVelocity = 4.35;
        actionMode = "doublejump";
        actionTimer = 0.34;
        onGround = false;
        return;
    }
    // Holding A after the second jump briefly slows the fall like a small glide.
    aHeld = true;
    actionMode = "glide";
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
    $("portalLabel").style.display = (portalNearby || brotherNearby) ? "block" : "none";
    if (brotherNearby) $("portalLabel").textContent = "ЭХО БРАТА РЯДОМ · НАЖМИ B";
    else if (portalNearby && nearestPortal && nearestPortal.targetIndex >= 0) {
        $("portalLabel").textContent = "ПОРТАЛ · " + availableLevels[nearestPortal.targetIndex].definition.name;
    } else {
        $("portalLabel").textContent = "ПОРТАЛ РЯДОМ · НАЖМИ B";
    }
    $("interact").style.opacity = portalNearby || brotherNearby ? "1" : "0.88";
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
    if (itemKeyForCurrentLoad === "arcade" || itemKeyForCurrentLoad === "climb") saveChallengeTime();
    const linked = nearestPortal && Number.isFinite(nearestPortal.targetIndex) ? nearestPortal.targetIndex : -1;
    const next = linked >= 0 ? linked : (currentLevelIndex + 1) % availableLevels.length;
    $("locationSelect").value = String(next);
    loadLevel(next);
}
function update(dt) {
    if (mixer) mixer.update(dt);
    animationTime += dt;
    if (actionTimer > 0) actionTimer = Math.max(0, actionTimer - dt);
    if (longJumpTimer > 0) longJumpTimer = Math.max(0, longJumpTimer - dt);
    if (diveTimer > 0) diveTimer = Math.max(0, diveTimer - dt);
    if (wallContactTimer > 0) wallContactTimer = Math.max(0, wallContactTimer - dt);
    if (actionTimer === 0 && actionMode !== "glide") actionMode = "";
    const inWater = isPlayerInWater();
    let x = moveX, z = moveZ;
    const length = Math.hypot(x, z);
    if (length > 1) { x /= length; z /= length; }
    const speed = inWater ? 2.0 : (longJumpTimer > 0 || diveTimer > 0 ? 5.0 : 3.55);
    const stepX = x * speed * dt;
    const stepZ = z * speed * dt;
    const nextX = player.position.x + Math.cos(yaw) * stepX + Math.sin(yaw) * stepZ;
    const nextZ = player.position.z - Math.sin(yaw) * stepX + Math.cos(yaw) * stepZ;
    if (!collidesAt(nextX, player.position.z, player.position.y)) player.position.x = nextX;
    else if (!onGround) wallContactTimer = 0.24;
    if (!collidesAt(player.position.x, nextZ, player.position.y)) player.position.z = nextZ;
    else if (!onGround) wallContactTimer = 0.24;

    if (bHeld && !onGround && !stompActive && performance.now() - bHoldStart > 330) {
        stompActive = true;
        actionMode = "stomp";
        actionTimer = 0.9;
        diveTimer = 0;
        verticalVelocity = -11.2;
    }
    if (aHeld && !onGround && jumpsUsed >= 2 && verticalVelocity < 0 && !stompActive) {
        verticalVelocity = Math.max(verticalVelocity, -1.6);
        actionMode = "glide";
    }

    const floor = sampleGround(player.position.x, player.position.z);
    if (floor === null) {
        if (onGround) { onGround = false; verticalVelocity = Math.min(verticalVelocity, 0); }
    } else if (onGround && floor <= player.position.y + 0.75 && floor >= player.position.y - 1.35) {
        player.position.y = floor;
    }

    if (!onGround) {
        if (inWater) verticalVelocity = Math.max(-2.2, verticalVelocity - 3.0 * dt);
        else verticalVelocity -= stompActive ? 25.0 * dt : 14.5 * dt;
        player.position.y += verticalVelocity * dt;
        const landing = sampleGround(player.position.x, player.position.z);
        if (landing !== null && verticalVelocity <= 0 && player.position.y <= landing + 0.16
                && player.position.y >= landing - 1.25) {
            player.position.y = landing;
            verticalVelocity = 0;
            onGround = true;
            jumpsUsed = 0;
            if (stompActive) {
                stompActive = false;
                verticalVelocity = 5.65;
                onGround = false;
                jumpsUsed = 1;
                actionMode = "stompboost";
                actionTimer = 0.55;
                makeImpactEffect();
                say("Удар о землю · усиленный отскок!");
            }
        }
    }

    if (player.position.y < spawnPoint.y - 20 || !Number.isFinite(player.position.y)
            || (worldBounds && (player.position.x < worldBounds.min.x - 12 || player.position.x > worldBounds.max.x + 12
            || player.position.z < worldBounds.min.z - 12 || player.position.z > worldBounds.max.z + 12))) {
        player.position.copy(spawnPoint);
        verticalVelocity = 0;
        onGround = true;
        jumpsUsed = 0;
        stompActive = false;
        actionMode = "";
        say("Возврат к точке появления");
    }

    if (impactEffect) {
        impactEffect.scale.multiplyScalar(1.035);
        impactEffect.material.opacity = Math.max(0, impactEffect.material.opacity - dt * 1.8);
        if (impactEffect.material.opacity <= 0.02) { scene.remove(impactEffect); impactEffect = null; }
    }
    updateBrotherEcho();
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
        const swing = walking ? Math.sin(animationTime * 9.5) * 0.42 : 0;
        Object.keys(savedBearParts).forEach(function (name) {
            const part = savedBearParts[name];
            const arm = name.indexOf("arm") === 0;
            const leg = name.indexOf("leg") === 0 || name.indexOf("foot") === 0;
            const sign = (name.indexOf("_r_") !== -1 || name.indexOf("foot_r") === 0) ? -1 : 1;
            if (arm || leg) part.node.rotation.x = part.x + swing * sign * (arm ? 1 : -1);
        });
        if (playerModel) {
            const baseY = Number.isFinite(playerModel.userData.baseY) ? playerModel.userData.baseY : 0;
            const bob = walking ? Math.abs(Math.sin(animationTime * 9.5)) * 0.035 : Math.sin(animationTime * 2.1) * 0.012;
            playerModel.position.y = baseY + bob;
            playerModel.rotation.z = walking ? Math.sin(animationTime * 9.5) * 0.022 : 0;
            playerModel.rotation.x = actionMode === "dive" ? -0.62
                : actionMode === "stomp" ? 0.72
                : actionMode === "longjump" ? -0.28
                : actionMode === "glide" ? -0.16
                : actionMode === "punch" ? 0.10
                : actionMode === "swim" ? -0.12 : 0;
            Object.keys(savedBearParts).forEach(function (name) {
                const part = savedBearParts[name];
                if (name === "head_14") {
                    part.node.rotation.x = part.x + Math.sin(animationTime * 2.2) * 0.045;
                    return;
                }
                if (name.indexOf("arm") === 0) {
                    if (actionMode === "punch") part.node.rotation.x = part.x - 1.0;
                    else if (actionMode === "dive") part.node.rotation.x = part.x + 0.55;
                    else if (actionMode === "stomp") part.node.rotation.x = part.x + 0.28;
                    else if (actionMode === "glide" || actionMode === "longjump" || actionMode === "jump" || actionMode === "doublejump") {
                        part.node.rotation.x = part.x - 0.42;
                        part.node.rotation.z = part.z + (name === "arm_l_4" ? 0.28 : -0.28);
                    } else if (actionMode === "swim") {
                        part.node.rotation.x = part.x + Math.sin(animationTime * 8) * 0.48;
                    }
                } else if ((name.indexOf("leg") === 0 || name.indexOf("foot") === 0) && actionMode === "stomp") {
                    part.node.rotation.x = part.x + 0.48;
                }
            });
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
    const targetY = player.position.y + 1.85;
    let distance = cameraDistance;
    const midX = (player.position.x + targetX) * 0.5;
    const midZ = (player.position.z + targetZ) * 0.5;
    if (collidesAt(midX, midZ, player.position.y + 0.72)) distance = 5.1;
    const px = player.position.x + Math.sin(yaw) * distance;
    const pz = player.position.z + Math.cos(yaw) * distance;
    camera.position.lerp(new T.Vector3(px, targetY, pz), Math.min(1, dt*5.5));
    camera.lookAt(player.position.x, player.position.y + 0.66, player.position.z);
}
function resize() {
    if (!renderer) return;
    const width = Math.max(1, window.innerWidth);
    const height = Math.max(1, window.innerHeight);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 0.9));
    renderer.setSize(width, height, false);
}
function loop() {
    requestAnimationFrame(loop);
    const dt = Math.min(0.04, clock.getDelta());
    if (cutsceneState) {
        updateChapterCutscene(dt);
    } else if (!paused) {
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
        const now = performance.now();
        if (now - lastCameraTap < 320) {
            yaw = 0.18;
            cameraDistance = 8.2;
            say("Камера возвращена за спину Баарена");
        }
        lastCameraTap = now;
        lookPointer = event.pointerId;
        lastLookX = event.clientX;
        lastLookY = event.clientY;
        $("game").setPointerCapture(event.pointerId);
    });
    $("game").addEventListener("pointermove", function (event) {
        if (lookPointer !== event.pointerId || paused) return;
        const dx = event.clientX - lastLookX;
        const dy = event.clientY - lastLookY;
        yaw -= dx * cameraSensitivity;
        cameraDistance = Math.max(4.5, Math.min(11.0, cameraDistance + dy * 0.014));
        lastLookX = event.clientX;
        lastLookY = event.clientY;
    });
    ["pointerup","pointercancel"].forEach(function (type) {
        $("game").addEventListener(type, function (event) {
            if (lookPointer === event.pointerId) lookPointer = null;
        });
    });
    $("jump").addEventListener("pointerdown", function (event) {
        event.preventDefault();
        aHeld = true;
        try { $("jump").setPointerCapture(event.pointerId); } catch (e) {}
        jump();
    });
    ["pointerup","pointercancel","lostpointercapture"].forEach(function (type) {
        $("jump").addEventListener(type, function () { aHeld = false; });
    });
    $("interact").addEventListener("pointerdown", function (event) {
        event.preventDefault();
        try { $("interact").setPointerCapture(event.pointerId); } catch (e) {}
        startBAction();
    });
    ["pointerup","pointercancel","lostpointercapture"].forEach(function (type) {
        $("interact").addEventListener(type, endBAction);
    });
    $("importButton").addEventListener("click", function () { $("fileInput").click(); });
    $("settingsButton").addEventListener("click", openSettingsPanel);
    if ($("skinButton")) $("skinButton").addEventListener("click", cycleSkin);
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
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 0.9));
        renderer.setSize(window.innerWidth, window.innerHeight, false);
        renderer.outputEncoding = T.sRGBEncoding;
        renderer.shadowMap.enabled = false;
        scene = new T.Scene();
        scene.background = new T.Color(0x8cc7dc);
        scene.fog = new T.Fog(0x8cc7dc, 24, 105);
        camera = new T.PerspectiveCamera(58, window.innerWidth/window.innerHeight, 0.08, 180);
        camera.position.set(0, 3.2, 8.2);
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
        clock = new T.Clock();
        setCoins(coins);
        setupControls();
        window.addEventListener("resize", resize, {passive:true});
        // Do not display the obsolete tutorial plane before the real Hub loads.
        setLoading("Загружаю оригинальные карты и модель Баарена…", 12);
        setTimeout(function () {
            if (!archive && !window.sba2ArchiveLoading) {
                setLoading("Не удалось автоматически открыть карты. Нажми «ИМПОРТ КАРТ», чтобы выбрать ZIP.", 0);
                $("importButton").style.display = "inline-block";
            }
        }, 45000);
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
