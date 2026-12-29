package com.verity.infinitecraft.offline;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RecipeEngine {
    public static final String WATER="WATER", FIRE="FIRE", EARTH="EARTH", AIR="AIR";
    public static final String LIFE="LIFE", PLANT="PLANT", ANIMAL="ANIMAL", SKY="SKY";
    public static final String WEATHER="WEATHER", STONE="STONE", METAL="METAL", FOOD="FOOD";
    public static final String TECH="TECH", SOCIAL="SOCIAL", MUSIC="MUSIC", MYTH="MYTH";
    public static final String HUMAN="HUMAN", PLACE="PLACE", MAGIC="MAGIC", MEME="MEME";
    public static final String VEHICLE="VEHICLE", BUILDING="BUILDING", UNKNOWN="UNKNOWN";

    private static final Map<String,String> RECIPES = new HashMap<>();
    private static final Map<String,String> KINDS = new HashMap<>();
    private static final Map<String,String> CATEGORY_RESULTS = new HashMap<>();
    private static final Set<String> WORDS = new HashSet<>();

    static {
        putKind(WATER, "вода море океан река озеро ручей пруд водопад дождь снег лёд лед пар туман облако облака роса лужа болото волна шторм водоворот фонтан родник источник водоросли");
        putKind(FIRE, "огонь пламя пожар искра дым уголь зола пепел жара костёр костер свеча факел молния энергия");
        putKind(EARTH, "земля почва грунт песок пустыня пыль глина грязь ил");
        putKind(AIR, "воздух ветер бриз ураган вихрь торнадо кислород атмосфера");
        putKind(LIFE, "жизнь душа клетка бактерия микроб организм эволюция");
        putKind(PLANT, "растение дерево лес трава цветок роза ромашка кактус куст лист листва семя зерно гриб грибы мох водоросли пшеница пшено бамбук");
        putKind(ANIMAL, "животное зверь кот кошка собака пёс пес щенок волк лиса медведь заяц кролик белка ёж еж олень лось тигр лев слон жираф зебра лошадь корова бык овца коза свинья курица петух утка гусь воробей голубь орёл орел сова ворон попугай пингвин рыба акула кит дельфин осьминог краб рак черепаха змея ящерица лягушка жаба бабочка пчела муравей паук комар муха");
        putKind(SKY, "солнце луна звезда созвездие космос галактика вселенная планета марс венера юпитер сатурн комета астероид метеорит метеор космонавт ракета спутник");
        putKind(WEATHER, "погода климат мороз жара метель пурга гроза радуга град иней изморозь");
        putKind(STONE, "камень скала гора горы вулкан минерал кристалл алмаз рубин изумруд гранит мрамор известняк галька булыжник");
        putKind(METAL, "металл железо сталь медь золото серебро бронза алюминий платина ртуть олово свинец");
        putKind(FOOD, "еда пища хлеб булка торт пирог печенье конфета шоколад сахар соль суп борщ каша сыр молоко масло яйцо мясо яблоко груша банан апельсин лимон клубника малина вишня арбуз дыня картофель картошка морковь капуста огурец помидор томат пицца бургер бутерброд мороженое чай кофе сок вода");
        putKind(TECH, "компьютер ноутбук телефон смартфон планшет интернет сайт приложение программа код робот искусственный интеллект нейросеть алгоритм сервер процессор микросхема монитор клавиатура мышь камера телевизор радио наушники микрофон колонка игра видеоигра консоль гаджет электричество батарея аккумулятор сеть вайфай wi-fi");
        putKind(SOCIAL, "тикток тиктокер tiktok телеграм telegram ютуб youtube вконтакте вк инстаграм instagram дискорд discord твич twitch реддит reddit соцсеть блог блогер стрим стример подписчик лайк комментарий мем мемы");
        putKind(MUSIC, "музыка песня мелодия ритм звук нота гитара пианино фортепиано барабан скрипка флейта труба синтезатор концерт певец певица");
        putKind(MYTH, "зевс посейдон афина афродита геракл аид арес аполлон артемида гермес гефест дионис перун велес даждьбог сварог морена ярила лада один тор локи фрейя одиссей циклоп минотавр дракон феникс единорог гном эльф тролль вампир оборотень русалка домовой леший баба-яга кощей");
        putKind(HUMAN, "человек мужчина женщина ребёнок ребенок младенец семья друг учитель ученик врач повар художник писатель актёр актер певец спортсмен");
        putKind(PLACE, "город деревня страна остров континент материк улица дорога парк школа университет магазин музей библиотека вокзал аэропорт порт замок крепость");
        putKind(MAGIC, "магия волшебство заклинание чары артефакт зелье волшебник маг ведьма колдун колдунья палочка книга");
        putKind(MEME, "окак сикс-севен six-seven брейнрот brainrot нейрослоп вайбкодинг иишка нишевый прайм-эра ларп вот такие дела собачка сова на скакалке колобок конторка синяк");
        putKind(VEHICLE, "машина автомобиль велосипед мотоцикл автобус троллейбус трамвай поезд электричка самолёт самолет вертолёт вертолет корабль лодка подводная лодка ракета");
        putKind(BUILDING, "дом здание башня мост небоскрёб небоскреб хижина избушка дворец храм церковь");
        
        recipe("вода","огонь","Пар");
        recipe("вода","земля","Грязь");
        recipe("вода","воздух","Туман");
        recipe("огонь","земля","Лава");
        recipe("огонь","воздух","Дым");
        recipe("земля","воздух","Пыль");
        recipe("камень","лава","Вулкан");
        recipe("вода","песок","Пляж");
        recipe("огонь","дерево","Уголь");
        recipe("вода","пар","Облако");
        recipe("облако","вода","Дождь");
        recipe("земля","дождь","Растение");
        recipe("растение","земля","Дерево");
        recipe("вода","жизнь","Рыба");
        recipe("вода","рыба","Водоросли");
        recipe("вода","гора","Водопад");
        recipe("камень","вода","Галька");
        recipe("камень","огонь","Метеорит");
        recipe("песок","огонь","Стекло");
        recipe("растение","огонь","Пепел");
        recipe("дерево","вода","Плот");
        recipe("облако","воздух","Небо");
        recipe("огонь","пар","Энергия");
        recipe("камень","воздух","Песок");
        recipe("вода","холод","Лёд");
        recipe("вода","молния","Энергия");
        recipe("пар","земля","Гейзер");
        recipe("дым","вода","Туман");
        recipe("лёд","солнце","Вода");
        recipe("солнце","вода","Радуга");
        recipe("солнце","земля","Пустыня");
        recipe("солнце","растение","Цветок");
        recipe("дождь","солнце","Радуга");
        recipe("море","земля","Пляж");
        recipe("океан","луна","Прилив");
        recipe("вулкан","вода","Камень");
        recipe("земля","семя","Растение");
        recipe("цветок","вода","Роса");
        recipe("дерево","огонь","Уголь");
        recipe("лес","огонь","Пожар");
        recipe("лес","вода","Болото");
        recipe("болото","жизнь","Лягушка");
        recipe("вода","яйцо","Рыба");
        recipe("рыба","воздух","Летучая рыба");
        recipe("рыба","земля","Амфибия");
        recipe("животное","вода","Рыба");
        recipe("животное","воздух","Птица");
        recipe("животное","растение","Травоядное");
        recipe("животное","огонь","Дракон");
        recipe("птица","вода","Утка");
        recipe("птица","ночь","Сова");
        recipe("кот","вода","Кот-рыболов");
        recipe("собака","волк","Пёс");
        recipe("собака","кот","Питомец");
        recipe("рыба","огонь","Жареная рыба");
        recipe("молоко","холод","Мороженое");
        recipe("молоко","бактерия","Йогурт");
        recipe("мука","вода","Тесто");
        recipe("тесто","огонь","Хлеб");
        recipe("хлеб","сыр","Бутерброд");
        recipe("хлеб","мясо","Бургер");
        recipe("тесто","сыр","Пицца");
        recipe("яблоко","солнце","Сидр");
        recipe("сахар","вода","Сироп");
        recipe("сахар","огонь","Карамель");
        recipe("какао","молоко","Шоколад");
        recipe("шоколад","молоко","Молочный шоколад");
        recipe("золото","огонь","Слиток");
        recipe("железо","уголь","Сталь");
        recipe("железо","огонь","Кузница");
        recipe("медь","олово","Бронза");
        recipe("сталь","огонь","Инструмент");
        recipe("камень","металл","Инструмент");
        recipe("дерево","камень","Инструмент");
        recipe("дерево","металл","Инструмент");
        recipe("инструмент","дерево","Дом");
        recipe("человек","дерево","Дом");
        recipe("человек","камень","Дом");
        recipe("человек","металл","Инструмент");
        recipe("дом","огонь","Камин");
        recipe("дом","вода","Плотина");
        recipe("дом","воздух","Ветряк");
        recipe("дом","электричество","Умный дом");
        recipe("город","дорога","Улица");
        recipe("дорога","машина","Транспорт");
        recipe("машина","электричество","Электромобиль");
        recipe("машина","воздух","Самолёт");
        recipe("лодка","огонь","Пароход");
        recipe("лодка","вода","Корабль");
        recipe("корабль","воздух","Дирижабль");
        recipe("поезд","электричество","Электричка");
        recipe("самолёт","космос","Ракета");
        recipe("ракета","человек","Космонавт");
        recipe("компьютер","интернет","Сайт");
        recipe("компьютер","код","Программа");
        recipe("код","музыка","Музыкальный плеер");
        recipe("телефон","интернет","Смартфон");
        recipe("телефон","камера","Смартфон");
        recipe("компьютер","экран","Монитор");
        recipe("робот","человек","Андроид");
        recipe("робот","животное","Робопитомец");
        recipe("интернет","видео","Видеохостинг");
        recipe("видео","музыка","Клип");
        recipe("видео","соцсеть","ТикТок");
        recipe("соцсеть","короткое видео","ТикТок");
        recipe("телефон","видео","Блог");
        recipe("стрим","игра","Стриминг");
        recipe("игра","робот","Игровой бот");
        recipe("игра","пиксель","Пиксельная игра");
        recipe("компьютер","игра","Видеоигра");
        recipe("интернет","мем","Вирусный мем");
        recipe("мем","кот","Кот-мем");
        recipe("мем","собака","Собака-мем");
        recipe("мем","сова","Сова на скакалке");
        recipe("нейросеть","мем","Нейрослоп");
        recipe("код","вайб","Вайбкодинг");
        recipe("видео","песня","Клип");
        recipe("телеграм","бот","Телеграм-бот");
        recipe("роблокс","игра","Плейс");
        recipe("майнкрафт","земля","Блок");
        recipe("майнкрафт","дерево","Доски");
        recipe("майнкрафт","камень","Булыжник");
        recipe("майнкрафт","зомби","Зомби");
        recipe("тикток","кот","Кот-мем");
        recipe("ютуб","видео","Канал");
        recipe("дискорд","игра","Игровой сервер");
        recipe("зевс","молния","Гром");
        recipe("зевс","гора","Олимп");
        recipe("посейдон","море","Тритон");
        recipe("афина","человек","Мудрость");
        recipe("аид","земля","Подземный мир");
        recipe("геракл","лев","Немейский лев");
        recipe("перун","молния","Гром");
        recipe("один","ворон","Мудрость");
        recipe("тор","молния","Гром");
        recipe("дракон","огонь","Пламя дракона");
        recipe("дракон","сокровище","Драконья пещера");
        recipe("единорог","радуга","Волшебство");
        recipe("феникс","пепел","Возрождение");
        recipe("русалка","море","Легенда");
        recipe("магия","книга","Гримуар");
        recipe("магия","палочка","Волшебник");
        recipe("зелье","растение","Лекарство");
        recipe("звезда","ночь","Созвездие");
        recipe("луна","вода","Прилив");
        recipe("планета","жизнь","Инопланетянин");
        recipe("космос","вода","Ледяная комета");
        recipe("солнце","огонь","Звезда");
        recipe("луна","солнце","Затмение");
        recipe("земля","луна","Спутник");
        recipe("метеорит","земля","Кратер");
        recipe("песня","интернет","Хит");
        recipe("песня","танец","Тренд");
        recipe("мем","интернет","Вирусный мем");
        recipe("кот","интернет","Кот в интернете");
        recipe("сова","интернет","Сова-мем");
        recipe("окак","мем","Окак-мем");
        recipe("сикс-севен","мем","Мем 6–7");
        recipe("брейнрот","интернет","Брейнрот-мем");
        recipe("нейрослоп","видео","Вирусный ролик");
        recipe("ларп","костюм","Косплей");
        recipe("прайм-эра","музыка","Ностальгия");
        recipe("собака","мем","Вот такие дела, собачка");

        category(WATER,FIRE,"Пар");
        category(WATER,EARTH,"Грязь");
        category(WATER,AIR,"Туман");
        category(FIRE,EARTH,"Лава");
        category(FIRE,AIR,"Дым");
        category(EARTH,AIR,"Пыль");
        category(LIFE,WATER,"Рыба");
        category(LIFE,EARTH,"Растение");
        category(PLANT,WATER,"Водоросли");
        category(PLANT,EARTH,"Дерево");
        category(ANIMAL,WATER,"Рыба");
        category(ANIMAL,AIR,"Птица");
        category(STONE,FIRE,"Вулкан");
        category(STONE,WATER,"Галька");
        category(METAL,FIRE,"Расплавленный металл");
        category(FOOD,FIRE,"Готовая еда");
        category(FOOD,WATER,"Суп");
        category(TECH,SOCIAL,"Социальная платформа");
        category(TECH,MUSIC,"Музыкальный сервис");
        category(TECH,ANIMAL,"Робопитомец");
        category(MYTH,SKY,"Божество неба");
        category(MYTH,WATER,"Морское божество");
        category(MYTH,FIRE,"Огненное божество");
        category(MEME,SOCIAL,"Вирусный мем");
        category(MUSIC,SOCIAL,"Музыкальный тренд");
        category(VEHICLE,TECH,"Электротранспорт");
        category(PLANT,WEATHER,"Цветение");
        category(WEATHER,SKY,"Радуга");
    }

    private RecipeEngine() { }

    private static void putKind(String kind, String words) {
        for (String word : words.split(" ")) {
            String key = norm(word);
            if (!key.isEmpty()) KINDS.put(key, kind);
        }
    }

    private static void recipe(String a, String b, String result) {
        RECIPES.put(pair(a,b), result);
    }

    private static void category(String a, String b, String result) {
        CATEGORY_RESULTS.put(pair(a,b), result);
    }

    private static String pair(String a, String b) {
        String x = norm(a), y = norm(b);
        return x.compareTo(y) <= 0 ? x + "|" + y : y + "|" + x;
    }

    public static String norm(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFC)
                .replace('ё','е');
    }

    public static String kindFor(String word) {
        String n = norm(word);
        String exact = KINDS.get(n);
        if (exact != null) return exact;
        if (n.contains("тикток") || n.contains("ютуб") || n.contains("телеграм") ||
                n.contains("дискорд") || n.contains("инстаграм") || n.contains("твич") ||
                n.contains("соцсет") || n.contains("блог") || n.contains("стрим")) return SOCIAL;
        if (n.contains("зевс") || n.contains("посейдон") || n.contains("афин") ||
                n.contains("перун") || n.contains("один") || n.contains("геркул")) return MYTH;
        if (n.contains("рыб") || n.contains("акул") || n.contains("дельфин") ||
                n.contains("кит") || n.contains("краб") || n.contains("осьминог")) return ANIMAL;
        if (n.contains("дерев") || n.contains("цвет") || n.contains("трав") ||
                n.contains("лист") || n.contains("лес")) return PLANT;
        if (n.contains("дожд") || n.contains("снег") || n.contains("гроз") ||
                n.contains("туман") || n.contains("облак") || n.contains("ветер")) return WEATHER;
        if (n.contains("кам") || n.contains("скал") || n.contains("гор") ||
                n.contains("пес") || n.contains("глин")) return STONE;
        if (n.contains("робот") || n.contains("компьют") || n.contains("телефон") ||
                n.contains("программ") || n.contains("интернет") || n.contains("код")) return TECH;
        if (n.endsWith("ость") || n.endsWith("ение") || n.endsWith("ание") ||
                n.endsWith("ство") || n.endsWith("ция")) return HUMAN;
        if (n.endsWith("ник") || n.endsWith("тель") || n.endsWith("арь")) return HUMAN;
        return UNKNOWN;
    }

    public static CraftItem combine(CraftItem first, CraftItem second) {
        String a = norm(first.name), b = norm(second.name);
        String result = RECIPES.get(pair(a,b));
        if (result != null) return new CraftItem(result, "Офлайн-рецепт: " + first.name + " + " + second.name + ".");
        String ka = kindFor(a), kb = kindFor(b);
        result = CATEGORY_RESULTS.get(pair(ka,kb));
        if (result != null && !UNKNOWN.equals(ka) && !UNKNOWN.equals(kb)) {
            return new CraftItem(result, "Комбинация категорий: " + first.name + " + " + second.name + ".");
        }
        if (ka.equals(WATER) && kb.equals(FOOD) || ka.equals(FOOD) && kb.equals(WATER))
            result = "Суп";
        else if (ka.equals(FIRE) && kb.equals(FOOD) || ka.equals(FOOD) && kb.equals(FIRE))
            result = "Готовая еда";
        else if (ka.equals(TECH) && kb.equals(ANIMAL) || ka.equals(ANIMAL) && kb.equals(TECH))
            result = "Робопитомец";
        else if (ka.equals(PLANT) && kb.equals(ANIMAL) || ka.equals(ANIMAL) && kb.equals(PLANT))
            result = "Экосистема";
        else if (ka.equals(MYTH) || kb.equals(MYTH))
            result = "Легенда";
        else if (ka.equals(MEME) || kb.equals(MEME))
            result = "Новый мем";
        else if (ka.equals(SOCIAL) || kb.equals(SOCIAL))
            result = "Вирусный тренд";
        else if (ka.equals(UNKNOWN) && kb.equals(UNKNOWN))
            result = "Гибрид: " + shortName(first.name) + " + " + shortName(second.name);
        else
            result = "Новая разновидность: " + shortName(first.name) + " и " + shortName(second.name);
        return new CraftItem(result, "Составной офлайн-результат. " + first.name + " + " + second.name + ".");
    }

    private static String shortName(String name) {
        String s = name == null ? "" : name.trim();
        return s.length() > 19 ? s.substring(0,18) + "…" : s;
    }

    public static boolean isKnownSpecialWord(String word) {
        return KINDS.containsKey(norm(word));
    }

    public static String specialWords() {
        return "ТикТок\nЮтуб\nТелеграм\nДискорд\nРоблокс\nМайнкрафт\nТвич\nВКонтакте\nИнстаграм\n" +
                "Зевс\nПосейдон\nАфина\nАид\nГеракл\nПерун\nОдин\nТор\nЛоки\n" +
                "Окак\nСикс-севен\nБрейнрот\nНейрослоп\nВайбкодинг\nИишка\nНишевый\nПрайм-эра\nЛарп\n" +
                "Вот такие дела, собачка\nСова на скакалке\nКолобок\nКот-мем";
    }
}
