import csv
import io
import datetime
import copy
import random
from urllib.parse import urlsplit
import hashlib
import hmac
import http.client
import queue
import time
import urllib.request
import urllib.error
import logging
import json
import re
import secrets
import threading

from controller import Controller, NONCE, ONLINE_SECONDS, write_atomic

TOKEN = re.compile(r"[A-Za-z0-9._-]{1,128}")
DEVICE_ID = re.compile(r"[a-f0-9]{24}")


def mac(token, message):
    return hmac.digest(token.encode(), message.encode(), "sha256").hex()


def digest(token):
    return hashlib.sha256(token.encode("ascii")).hexdigest()


KINDS = ("word_image", "image_word", "missing", "recall", "letters", "pairs")
INTERVALS = (1, 3, 7, 14, 30, 60)
CONFUSION_GROUPS = (
    # Original baseline groups
    {"email", "envelope", "letter", "stamp", "postcard"},
    {"building", "house", "factory", "hospital", "apartment", "flat", "hotel", "office",
     "school", "castle", "skyscraper", "city", "town", "village", "bank", "library",
     "museum", "police", "station", "restaurant", "cafe", "cinema", "theatre",
     "shop", "supermarket", "market"},
    {"planet", "world", "earth"},
    {"food", "apple", "banana", "fruit"},
    # Animals
    {"cat", "kitten"},
    {"dog", "puppy"},
    {"mouse", "mice"},
    {"duck", "swan", "bird", "chicken", "hen"},
    {"goat", "sheep"},
    {"bee", "fly", "beetle", "insect"},
    {"snail", "slow"},
    {"bat", "bird"},
    {"shark", "whale", "dolphin", "fish"},
    {"frog", "lizard", "crocodile"},
    {"horse", "donkey", "zebra"},
    {"lion", "tiger", "leopard", "cat"},
    # Food & drink
    {"bread", "sandwich", "toast"},
    {"cake", "biscuit", "pie", "birthday", "cookie"},
    {"tea", "coffee", "cup"},
    {"lemon", "lime", "lemonade", "orange"},
    {"noodles", "pasta", "spaghetti"},
    {"milk", "water", "juice", "drink", "glass"},
    {"carrot", "vegetable", "onion", "potato"},
    {"meat", "chicken", "sausage", "burger"},
    {"butter", "cheese"},
    {"sugar", "salt", "flour"},
    {"jam", "honey"},
    {"sweet", "sweets", "candy", "chocolate"},
    # Household & furniture
    {"sofa", "armchair", "chair", "seat"},
    {"cup", "glass", "bowl", "plate", "mug"},
    {"mat", "rug", "carpet"},
    {"bed", "bedroom"},
    {"bath", "bathroom", "shower"},
    {"cooker", "oven", "kitchen", "stove"},
    {"fridge", "cupboard", "shelf"},
    {"lamp", "light", "torch"},
    {"fork", "knife", "spoon"},
    {"door", "close", "closed", "open"},
    {"stairs", "step"},
    {"clock", "watch", "time"},
    {"mirror", "window"},
    # Transport & roads
    {"boat", "ship", "sail", "sailing"},
    {"car", "taxi", "van"},
    {"bus", "truck", "lorry", "ambulance", "fire"},
    {"bike", "bicycle", "motorbike"},
    {"road", "street", "path", "motorway", "bridge"},
    {"plane", "airplane", "helicopter", "airport"},
    {"train", "station", "railway"},
    # Clothes & body
    {"coat", "jacket", "sweater", "shirt", "tshirt", "clothes"},
    {"hat", "cap", "helmet", "crown"},
    {"shoe", "boots", "trainers", "sock"},
    {"jeans", "trousers", "shorts"},
    {"dress", "skirt"},
    {"glasses", "sunglasses"},
    {"tooth", "teeth"},
    {"foot", "feet", "step"},
    {"hand", "finger", "point", "push", "pull", "wave"},
    {"head", "face", "hair", "beard", "moustache"},
    {"eye", "see", "look"},
    {"ear", "hear", "listen"},
    {"mouth", "smile", "laugh", "shout", "speak", "talk", "eat"},
    # People & jobs
    {"man", "boy", "father", "dad", "husband", "grandfather", "old"},
    {"woman", "girl", "mother", "mum", "wife", "grandmother"},
    {"child", "children", "baby", "brother", "sister", "son", "daughter"},
    {"doctor", "nurse", "dentist", "hospital"},
    {"teacher", "teach", "school", "classroom", "board"},
    {"farmer", "farm"},
    {"cook", "chef", "kitchen"},
    {"driver", "bus", "taxi"},
    {"photographer", "photo", "camera", "picture"},
    {"singer", "sing", "band", "concert", "music"},
    # Places & entertainment overlaps
    {"cinema", "film", "movie", "theatre"},
    {"restaurant", "cafe", "kitchen"},
    {"shop", "shopping", "supermarket", "market"},
    # Nature & weather
    {"river", "stream", "waterfall"},
    {"pond", "lake", "pool", "sea", "ocean", "beach"},
    {"forest", "jungle", "wood", "tree"},
    {"hill", "mountain", "volcano"},
    {"rock", "stone"},
    {"leaf", "leaves", "plant", "grass", "flower"},
    {"snow", "snowball", "snowman", "ice", "winter", "cold"},
    {"rain", "storm", "cloud", "weather", "wet", "drop", "water"},
    {"sun", "sunny", "hot", "warm", "fire", "summer"},
    {"wind", "windy", "cloud"},
    {"moon", "star", "sky", "night"},
    # School & media
    {"book", "magazine", "newspaper", "comic", "diary", "dictionary", "notebook"},
    {"pen", "pencil", "crayon", "brush"},
    {"phone", "mobile", "tablet", "computer", "laptop", "screen", "television"},
    {"draw", "drawing", "paint", "painting", "picture", "photo"},
    # Sports & music
    {"skateboard", "skateboarding", "snowboard", "snowboarding"},
    {"ski", "skiing"},
    {"skate", "skating"},
    {"swim", "swimming", "pool"},
    {"fish", "fishing"},
    {"ball", "football", "basketball", "volleyball", "tennis", "baseball", "golf"},
    {"band", "concert", "instrument", "music", "guitar", "drum", "piano", "violin"},
    # Directions & prepositions
    {"above", "over", "top", "up"},
    {"below", "under", "bottom", "down"},
    {"in", "inside"},
    {"out", "outside"},
    {"behind", "front", "between", "middle", "opposite"},
    {"left", "right"},
    {"north", "south", "east", "west"},
    # Colors, shapes & materials
    {"blue", "green", "red", "yellow", "pink", "purple", "black", "white",
     "brown", "grey", "orange", "colour"},
    {"gold", "silver", "ring", "necklace", "bracelet"},
    {"shape", "circle", "square", "triangle", "star", "round"},
    {"paper", "card", "wood", "glass", "metal", "plastic"},
    # Adjectives, states & actions
    {"happy", "smile", "laugh", "excited"},
    {"sad", "cry", "unhappy"},
    {"frightened", "scary", "monster"},
    {"big", "huge", "large", "tall"},
    {"small", "little", "short", "thin"},
    {"walk", "run", "hop", "jump", "fast", "race"},
    {"wake", "awake"},
    {"sleep", "asleep", "tired", "bed"},
    {"sick", "ill", "headache", "toothache", "temperature"},
    {"break", "broken"},
    {"speak", "talk", "chat", "shout", "call", "message", "text"},
    {"give", "present", "gift", "birthday"},
    {"clean", "wash", "soap", "dirty"},
    {"heavy", "light"},
    {"empty", "full"},
    {"new", "old"},
    {"rich", "money", "bank"},
)



class CatalogRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, msg, headers, newurl):
        raise ValueError("Catalog redirects are disabled")


class DailyStudyLimit(ValueError):
    pass


class Learning:
    YOUNG_ART = re.compile(r"art/20[0-9]{3}\.png")

    def __init__(self, cache):
        self.version = ""
        self.cache = cache
        self.words = {}
        self.details = {}
        self.pos = {}
        self.levels = {}
        self.b1 = set()
        self.senses = {}
        self.young_art = {}
        self.banks = {"young": {}, "b1": {}}
        if cache.exists():
            try:
                self.load(cache.read_bytes())
            except (OSError, ValueError, TypeError, KeyError):
                logging.warning("Vocabulary cache could not be read")

    @staticmethod
    def parse(raw):
        data = json.loads(raw)
        if not isinstance(data, list) or len(data) > 30000:
            raise ValueError("Invalid vocabulary catalog")
        words = {}
        images = set()
        young_images = set()
        for item in data:
            word = item["word"]
            if "senses" in item:
                senses = item["senses"]
                if (not isinstance(senses, dict) or not 1 <= len(senses) <= 6
                        or any(k not in Learning.POS_LABELS or not isinstance(v, str)
                               or not 1 <= len(v.strip()) <= 120 for k, v in senses.items())):
                    raise ValueError("Invalid vocabulary senses")
            extra = item.get("banks", [])
            if not isinstance(extra, list) or len(extra) > 32 or any(
                    not isinstance(v, str) or not re.fullmatch("[a-z][a-z0-9_-]{0,31}", v) for v in extra):
                raise ValueError("Invalid membership")
            if "pos" in item and (not isinstance(item["pos"], list) or len(item["pos"]) > 6
                                  or any(c not in Learning.POS_LABELS for c in item["pos"])):
                raise ValueError("Invalid vocabulary part of speech")
            if "meaning" in item and (not isinstance(item["meaning"], str)
                                      or not 1 <= len(item["meaning"].strip()) <= 120):
                raise ValueError("Invalid vocabulary meaning")
            if "young_art" in item:
                meta = item["young_art"]
                if (item.get("level") not in ("starters", "movers", "flyers")
                        or not isinstance(meta, dict)
                        or set(meta) not in ({"image"}, {"image", "sentence"})
                        or not isinstance(meta["image"], str) or not Learning.YOUNG_ART.fullmatch(meta["image"])
                        or meta["image"] in young_images or not item.get("meaning")):
                    raise ValueError("Invalid Young Learners art")
                if "sentence" in meta:
                    sentence = meta["sentence"]
                    if (not isinstance(sentence, str) or not 8 <= len(sentence) <= 180
                            or sentence.count("___") != 1 or "_" in sentence.replace("___", "")
                            or not sentence.isprintable() or re.search(r"\b" + re.escape(word) + r"\b", sentence, re.I)):
                        raise ValueError("Invalid sentence clue")
                young_images.add(meta["image"])
            image = item.get("image", "")
            if isinstance(image, str) and Learning.YOUNG_ART.fullmatch(image):
                raise ValueError("Reserved Young Learners art path")
            if not image and (extra or item.get("level") in ("starters", "movers", "flyers", "b1", "b2", "c1", "c2")):
                if image != "" or not re.fullmatch("[a-z]{2,24}", word) or word in words:
                    raise ValueError("Invalid text entry")
                words[word] = ""
                continue
            art = re.fullmatch(r"art/[0-9]{3,5}\.png", image)
            legacy = 1 <= len(image) <= 16 and not image.isascii() and image.isprintable()
            if not re.fullmatch("[a-z]{2,24}", word) or not (art or legacy):
                raise ValueError("Invalid vocabulary entry")
            if art and (not extra and item.get("level") not in ("starters", "movers", "flyers", "b1", "b2", "c1", "c2")
                        or item.get("part_of_speech") not in ("noun", "verb", "adjective", "adverb")
                        or not isinstance(item.get("meaning"), str) or not 1 <= len(item["meaning"]) <= 120):
                raise ValueError("Invalid vocabulary metadata")
            if (word in words and words[word] != image) or (image in images and word not in words):
                raise ValueError("Ambiguous vocabulary illustration")
            words[word] = image
            images.add(image)
        return words

    POS_LABELS = {"n": "danh từ", "v": "động từ", "adj": "tính từ", "adv": "trạng từ", "prep": "giới từ",
                  "pron": "đại từ", "det": "từ hạn định", "conj": "liên từ", "excl": "thán từ",
                  "int": "từ để hỏi", "poss": "từ sở hữu", "dis": "từ nối lời nói"}

    @classmethod
    def pos_label(cls, codes):
        return ", ".join(cls.POS_LABELS[c] for c in codes if c in cls.POS_LABELS)

    def load(self, raw):
        words = self.parse(raw)
        self.version = hashlib.sha256(raw if isinstance(raw, bytes) else raw.encode()).hexdigest()
        rows = json.loads(raw)
        self.details = {r["word"]: r["meaning"] for r in rows if "meaning" in r}
        self.levels = {r["word"]: r.get("level", "starters") for r in rows}
        self.pos = {r["word"]: self.pos_label(r["pos"]) for r in rows if r.get("pos")}
        self.senses = {r["word"]: r["senses"] for r in rows if "senses" in r}
        banks = {"young": {}, "b1": {}}
        for r in rows:
            w = r["word"]
            level = self.levels[w]
            memberships = set(r.get("banks", []))
            if level in ("starters", "movers", "flyers"):
                memberships.add("young")
            elif level in ("b1", "b2", "c1", "c2"):
                memberships.add(level)
            if r.get("b1"):
                memberships.add("b1")
            for name in memberships:
                banks.setdefault(name, {})[w] = words[w]
        self.young_art = {r["word"]: r["young_art"] for r in rows if "young_art" in r}
        self.words, self.banks, self.b1 = words, banks, set(banks["b1"])

    def update(self, url):
        if not url:
            return
        parsed = urlsplit(url)
        if parsed.scheme != "https" or parsed.hostname != "raw.githubusercontent.com" or parsed.port:
            raise ValueError("Use HTTPS raw.githubusercontent.com catalog")
        # The administrator configures this trusted source in config.json.
        opener = urllib.request.build_opener(CatalogRedirect())
        with opener.open(url, timeout=8) as response:
            raw = response.read(4194305)
        if len(raw) > 4194304:
            raise ValueError("Vocabulary catalog too large")
        self.parse(raw)
        write_atomic(self.cache, json.loads(raw))
        self.load(raw)

    def bank(self, name):
        return self.banks.get(name, {}).copy()

    def lesson(self, progress, now, name="young", interactive=False, daily=None, writing_prompts=False, young_art=False):
        day = int((now + 25200) // 86400)
        daily = daily or {"rounds": 0, "words": {}}
        encountered = daily["words"]
        repeats = {word for word, row in encountered.items() if row["count"] == 1
                   and row["wrong"] and row["repeat_after"] <= daily["rounds"]}
        pool = self.bank(name)
        for word, row in progress.items():
            if word in self.words and row["due"] <= day:
                pool[word] = self.words[word]
        pool.update({word: self.words[word] for word in repeats if word in self.words})
        # Apply after merging due words and wrong answers, including shared B1 items.
        young_art = interactive and young_art
        art = self.young_art
        pool = {w: ("" if "sentence" in art[w] else art[w]["image"] if young_art else image)
                if w in art else image for w, image in pool.items()}
        if interactive:
            pool = {w: image if image.startswith("art/") else "" for w, image in pool.items()
                    if self.details.get(w) or image.startswith("art/")}
        if len(pool) < 10:
            raise ValueError("Chưa có dữ liệu")
        eligible = [word for word in pool if word not in encountered or word in repeats]
        if len(eligible) < 10:
            raise DailyStudyLimit("Đã hết từ phù hợp hôm nay.")
        illustrated = [w for w in pool if pool[w]]
        captions = {pool[w]: self.details[w] for w in illustrated if w in self.details}
        candidates = random.sample(eligible, len(eligible))
        new = [w for w in candidates if w not in progress and w not in repeats]
        weak = [w for w in candidates if w in repeats or (w in progress and progress[w]["level"] <= 0
                and progress[w]["due"] <= day)]
        due = [w for w in candidates if w in progress and w not in repeats and progress[w]["level"] > 0
               and progress[w]["due"] <= day]
        weak.sort(key=lambda w: (w not in repeats, progress.get(w, {}).get("due", day)))
        due.sort(key=lambda w: progress[w]["due"])
        early = [w for w in candidates if w in progress and w not in repeats and progress[w]["due"] > day]
        early.sort(key=lambda w: progress[w].get("seen", -1))
        if not progress and name == "young":
            chosen = [w for level, n in (("starters", 3), ("movers", 4), ("flyers", 3))
                      for w in [v for v in new if self.levels[v] == level][:n]]
        else:
            chosen = new[:4] + weak[:3] + due[:3]
        words = list(dict.fromkeys(chosen + due + weak + new + early))[:10]
        if not progress:
            for w in candidates:
                if sum(bool(pool[v]) for v in words) >= (5 if interactive else 3):
                    break
                if pool[w] and w not in words:
                    slot = next((i for i, v in enumerate(words)
                                 if not pool[v] and self.levels[v] == self.levels[w]), None)
                    if slot is not None:
                        words[slot] = w
        words.sort(key=lambda w: progress.get(w, {}).get("level", -1))
        # Keep grouped image matching for non-interactive clients only.
        picture_kinds = ("word_image", "image_word") if interactive else ("word_image", "image_word", "pairs")
        pictures = [w for w in words if pool[w]][:len(picture_kinds)] if len(illustrated) >= 4 else []
        tasks = list(zip(pictures, picture_kinds))
        writing_modes = {}
        if interactive and writing_prompts:
            # Reserve one picture and one unambiguous Vietnamese clue, if available.
            picture = next((w for w in words if w not in pictures and pool[w]), None)
            if picture:
                writing_modes[picture] = "picture"
            gloss_counts = {}
            for w in pool:
                gloss = self.details.get(w, "").strip().casefold()
                if gloss:
                    gloss_counts[gloss] = gloss_counts.get(gloss, 0) + 1
            vi_word = next((w for w in sorted(words, key=lambda word: bool(pool[word]))
                            if w not in pictures and w not in writing_modes
                            and gloss_counts.get(self.details.get(w, "").strip().casefold()) == 1), None)
            if vi_word:
                writing_modes[vi_word] = "vi"
            if young_art:
                context_word = next((w for w in words if w not in pictures and w not in writing_modes
                                     and "sentence" in art.get(w, {})), None)
                # With only one available context word, vary the existing Vietnamese prompt.
                if context_word is None and vi_word and "sentence" in art.get(vi_word, {}):
                    context_word = vi_word
                if context_word:
                    writing_modes[context_word] = "context"
        meaning_words = set()
        distractors = []
        if interactive:
            # Reserve distinct correct meanings before drawing distractors without replacement.
            available = {}
            for w in pool:
                value = self.details.get(w, "").strip()
                if value:
                    available[value.casefold()] = value
            limit = min(3, len(available) // 3)
            for w in sorted(words, key=lambda w: not pool[w]):
                if len(meaning_words) == limit:
                    break
                key = self.details.get(w, "").strip().casefold()
                if w not in pictures and w not in writing_modes and key in available:
                    meaning_words.add(w)
                    del available[key]
            targets = {self.details.get(w, "").strip().casefold() for w in words}
            extras = [v for k, v in available.items() if k not in targets]
            # Small banks can borrow meanings from other exercises in the same lesson.
            small_bank = len(extras) < 2 * len(meaning_words)
            if small_bank:
                extras = list(available.values())
            distractors = random.sample(extras, min(2 * len(words), len(extras)))
            adaptive_slots = 0 if small_bank else len(distractors) // 2 - len(meaning_words)
        text_kinds = []
        for word in words:
            if word in pictures:
                continue
            if word in meaning_words:
                tasks.append((word, "meaning"))
                continue
            if word in writing_modes:
                tasks.append((word, "missing"))
                continue
            # Old clients still understand missing-letter and letter-order questions.
            kind = "letters"
            if pool[word] or self.details.get(word):
                if not text_kinds:
                    text_kinds = ["missing", "letters"]
                    if any(kind == "letters" for _, kind in tasks):
                        random.shuffle(text_kinds)
                kind = text_kinds.pop(0)
            tasks.append((word, kind))
        random.shuffle(tasks)
        questions, answers = [], []
        for word, kind in tasks:
            image = pool[word]
            question = dict(kind=kind, image=image)
            if not image and word in self.details:
                question["hint"] = self.details[word]
            answer = word
            if kind in ("word_image", "image_word", "pairs"):
                # Similar pictures can make more than one choice defensible.
                excluded = {word}.union(*(g for g in CONFUSION_GROUPS if word in g))
                others = [w for w in illustrated if w not in excluded]
                if len(others) < 3:
                    others = [w for w in illustrated if w != word]
            gloss_key = self.details.get(word, "").strip().casefold()
            if (interactive and not image and kind != "meaning" and word not in writing_modes
                    and adaptive_slots > 0 and gloss_key in available
                    and progress.get(word, {}).get("level", 0) >= 2 and not progress[word].get("meaning_correct")):
                del available[gloss_key]
                adaptive_slots -= 1
                kind = "meaning"
            if kind == "meaning":
                answer = self.details[word].strip()
                choices = [answer, distractors.pop(), distractors.pop()]
                random.shuffle(choices)
                question = dict(kind=kind, word=word, options=choices)
            elif kind == "word_image":
                question = dict(kind=kind, word=word, options=random.sample(
                    [image] + random.sample([pool[w] for w in others], 3), 4))
                answer = image
            elif kind == "image_word":
                question["options"] = random.sample([word] + random.sample(
                    others, 3), 4)
            elif kind == "missing":
                mode = writing_modes.get(word)
                if mode == "picture":
                    question["prompt_mode"] = mode
                elif mode == "context":
                    question = dict(kind=kind, prompt_mode=mode, image=art[word]["image"],
                                    sentence=art[word]["sentence"], initial=word[0], letters=len(word))
                elif mode == "vi":
                    # Don't send the expected English word or reveal it via another field.
                    question = dict(kind=kind, prompt_mode=mode, hint=self.details[word].strip())
                else:
                    pos = random.randrange(len(word))
                    question["word"] = word[:pos] + "_" + word[pos + 1:]
                    answer = word[pos]
            elif kind == "letters":
                shuffled = "".join(random.sample(list(word), len(word)))
                question["word"] = shuffled if shuffled != word else word[1:] + word[:1]
            elif kind == "pairs":
                pairs = [word]
                pool_pairs = list(others)
                random.shuffle(pool_pairs)
                for cand in pool_pairs:
                    if len(pairs) == 3:
                        break
                    cand_excl = {cand}.union(*(g for g in CONFUSION_GROUPS if cand in g))
                    if not any(p in cand_excl for p in pairs):
                        pairs.append(cand)
                if len(pairs) < 3:
                    pairs += [w for w in others if w not in pairs][:3 - len(pairs)]
                images = [pool[w] for w in pairs]
                random.shuffle(images)
                question = dict(kind=kind, words=pairs, options=images)
                answer = "|".join(pool[w] for w in pairs)
            paths = question.get("options", []) + [question.get("image", "")]
            fallback = {path: captions[path] for path in paths if path in captions}
            if fallback:
                question["captions"] = fallback
            questions.append(question)
            answers.append([word, answer])
        return dict(id=secrets.token_hex(16), questions=questions, answers=answers, created=now,
                    meanings={word: self.details[word] for word in words if word in self.details},
                    pos={word: self.pos[word] for word in words if self.pos.get(word)})


def advance(progress, answers, submitted, day):
    score = 0
    for (word, expected), value in zip(answers, submitted):
        correct = value.strip().lower() == expected
        score += correct
        old = progress.get(word, {})
        if not correct:
            progress[word] = dict(level=-1, due=day, seen=day)
        elif old.get("level", -1) < 0 or (old.get("seen") != day and old["due"] <= day):
            stage = min(old.get("level", -1) + 1, len(INTERVALS) - 1)
            progress[word] = dict(level=stage, due=day + INTERVALS[stage], seen=day)
    return score


class DeviceRegistry:
    def __init__(self, previous_state, previous_token=None, clock=None):
        self.profile_path = previous_state.with_name("learners.json")
        self.profiles = json.loads(self.profile_path.read_text("utf8")) if self.profile_path.exists() else {}
        for ident, profile in self.profiles.items():
            if not NONCE.fullmatch(ident):
                raise ValueError("Invalid learner ID")
            lesson = profile.get("lesson")
            path = self.draft_path(ident)
            if lesson and path.exists():
                saved = json.loads(path.read_text("utf8"))
                if saved["id"] == lesson["id"]:
                    lesson["draft"] = saved["draft"]
                    if "draft_day" in saved:
                        lesson["draft_day"] = saved["draft_day"]
        self.study = Learning(previous_state.with_name("cambridge-vocabulary.json"))
        self.relay = None
        self.versions = {}
        self.webapp_path = previous_state.with_name("webapp.json")
        self.webapp_lock = threading.Lock()
        self.webapp_invalid = False
        self.previous_state = previous_state
        self.path = previous_state.with_name("devices.json")
        self.clock = clock
        self.tickets = {}
        self.lock = threading.Lock()
        self.storage_failed = False
        self.entries = {}
        if self.path.exists():
            rows = json.loads(self.path.read_text(encoding="utf-8"))
            self.entries = {entry["id"]: entry for entry in rows}
        elif previous_token:
            self.validate_token(previous_token)
            key = secrets.token_hex(12)
            self.entries[key] = dict(id=key, name="Máy tính bảng", token=digest(previous_token),
                                     token_value=previous_token, legacy=True)
            write_atomic(self.path, list(self.entries.values()))
        self.controllers = {}
        for key, entry in self.entries.items():
            if not DEVICE_ID.fullmatch(key):
                raise ValueError("Invalid device id")
            self.controllers[key] = self.make_controller(key, entry.get("legacy", False))
        self.by_digest = {entry["token"]: key for key, entry in self.entries.items()}

    def make_controller(self, key, legacy=False):
        path = self.previous_state if legacy else self.previous_state.with_name("device-" + key + ".json")
        return Controller(path, self.clock) if self.clock is not None else Controller(path)

    def validate_token(self, token):
        if not isinstance(token, str) or not TOKEN.fullmatch(token):
            raise ValueError("Invalid device token")

    def validate_name(self, name, current=None):
        if not isinstance(name, str):
            raise ValueError("Invalid name")
        name = name.strip()
        if not 1 <= len(name) <= 32 or not name.isprintable():
            raise ValueError("Invalid name")
        if any(k != current and e["name"].casefold() == name.casefold() for k, e in self.entries.items()):
            raise ValueError("Duplicate name")
        return name

    def create(self, name, token):
        if token == "":
            token = secrets.token_urlsafe(24)
        self.validate_token(token)
        value = digest(token)
        with self.lock:
            name = self.validate_name(name)
            if value in self.by_digest:
                raise ValueError("Duplicate token")
            key = secrets.token_hex(12)
            while key in self.entries:
                key = secrets.token_hex(12)
            entry = dict(id=key, name=name, token=value, token_value=token)
            controller = self.make_controller(key)
            self.save([*self.entries.values(), entry])
            self.entries[key] = entry
            self.controllers[key] = controller
            self.by_digest[value] = key
            if self.relay:
                self.relay.request_sync()
            return self.public(entry)

    def rename(self, key, name):
        with self.lock:
            if key not in self.entries:
                return None
            name = self.validate_name(name, key)
            updated = dict(self.entries[key], name=name)
            self.save([updated if k == key else e for k, e in self.entries.items()])
            self.entries[key] = updated
            if self.relay:
                self.relay.request_sync()
            return self.public(updated)

    @staticmethod
    def public(entry):
        return dict(id=entry["id"], name=entry["name"], paired="client" in entry)

    def save(self, entries):
        if self.storage_failed:
            raise OSError("Device registry persistence failed; restart after checking storage")
        try:
            write_atomic(self.path, entries)
        except OSError:
            self.storage_failed = True
            raise

    def load_webapp(self, config):
        try:
            if self.webapp_path.exists():
                url = json.loads(self.webapp_path.read_text(encoding="utf-8"))["url"]
                secret = ""
            else:
                url = config.get("error_webapp")
                secret = config.get("error_secret", "")
            if url:
                self.relay = ErrorRelay(url, secret)
                self.relay.attach(self)
        except (ValueError, KeyError, OSError, TypeError):
            self.webapp_invalid = True

    def webapp_status(self):
        with self.lock:
            relay = self.relay
            if not relay:
                return {"enabled": False, "invalid": self.webapp_invalid}
            with relay.lock:
                return dict(enabled=True, suffix=relay.url.split("/")[-2][-6:],
                            signed=bool(relay.secret), last=relay.last_result, sync=dict(relay.progress),
                            pending=len(relay.pending), tested=relay.tested)

    def configure_webapp(self, action, url):
        if action not in ("save", "test", "disable", "sync", "history") or not isinstance(url, str):
            raise ValueError("Bad action")
        if not self.webapp_lock.acquire(blocking=False):
            return 409, {"error": "busy"}
        try:
            current = self.relay
            if action in ("sync", "history"):
                if not current:
                    raise ValueError("Not configured")
                current.request_sync(action == "history")
                return 200, self.webapp_status()
            if action == "test":
                if not current:
                    raise ValueError("Not configured")
                candidate = current
            elif action == "save":
                candidate = ErrorRelay(url.strip(), start=False)
            else:
                candidate = None
            if candidate:
                # Compatible with the deployed receiver. One unique sample per manual test.
                event = dict(device="0"*24, id=secrets.token_hex(16), platform="android",
                             version="TEST", code="network", detail=0, at=int(time.time()*1000))
                issue = candidate.send(event)
                if issue:
                    return 502, {"error": issue}
                candidate.tested = time.time()
            if action != "test":
                # Service credentials under /etc are read-only. Persist just the override
                # in the private systemd state directory, including an explicit off switch.
                write_atomic(self.webapp_path, {"url": candidate.url if candidate else ""})
                with self.lock:
                    if current:
                        current.stop()
                    self.relay = candidate
                    self.webapp_invalid = False
                    if candidate:
                        candidate.start()
                        candidate.attach(self)
            return 200, self.webapp_status()
        finally:
            self.webapp_lock.release()

    def list(self):
        with self.lock:
            rows = []
            for key, entry in self.entries.items():
                controller = self.controllers[key]
                with controller.lock:
                    report = controller.report or {}
                    interval = report.get("poll_seconds")
                    last_seen = report.get("seen")
                    online = last_seen is not None and controller.clock() - last_seen < (
                        2 * interval + 10 if interval else ONLINE_SECONDS)
                    rows.append(dict(self.public(entry), **self.study_summary(controller),
                                     online=online, last_seen=last_seen,
                                     platform=report.get("platform")))
            return rows

    def get(self, key):
        with self.lock:
            return self.controllers.get(key) if isinstance(key, str) else None

    def token(self, key):
        with self.lock:
            entry = self.entries.get(key)
            return entry.get("token_value") if entry else None

    def disconnect(self, key):
        with self.lock:
            entry = self.entries.get(key)
            if entry is None:
                return None
            self.controllers[key].disconnect()
            updated = dict(entry)
            updated.pop("client", None)
            self.save([updated if k == key else e for k, e in self.entries.items()])
            self.entries[key] = updated
            if self.relay:
                self.relay.request_sync()
            return self.public(updated)

    def identify(self, body, base):
        nonce = body.get("nonce")
        if not isinstance(nonce, str) or not NONCE.fullmatch(nonce):
            raise ValueError("Invalid challenge")
        hint = body.get("hint")
        if not isinstance(hint, str) or not re.fullmatch("[0-9a-f]{64}", hint):
            return None
        with self.lock:
            for key, entry in self.entries.items():
                token = entry.get("token_value")
                if not token or not hmac.compare_digest(mac(token, "find:" + nonce), hint):
                    continue
                ticket = secrets.token_hex(16)
                if len(self.tickets) >= 256:
                    self.tickets.pop(next(iter(self.tickets)))
                self.tickets[ticket] = (key, time.monotonic() + 15)
                return dict(ticket=ticket, proof=mac(token, f"server:{base}:{nonce}:{ticket}"))
        return None

    def renew(self, token):
        # One-use successor carried inside the signed reply.
        with self.lock:
            key = self.by_digest.get(digest(token))
            if key is None:
                return None
            ticket = secrets.token_hex(16)
            if len(self.tickets) >= 256:
                self.tickets.pop(next(iter(self.tickets)))
            self.tickets[ticket] = (key, time.monotonic() + 300)
            return ticket

    def authorize_ticket(self, authorization, path, raw):
        ticket, _, signature = authorization[6:].partition(".")
        if not NONCE.fullmatch(ticket) or not re.fullmatch("[0-9a-f]{64}", signature):
            return None
        with self.lock:
            key, until = self.tickets.pop(ticket, (None, 0))
            entry = self.entries.get(key)
            if not entry or time.monotonic() >= until:
                return None
            token = entry["token_value"]
            if hmac.compare_digest(mac(token, f"request:{ticket}:{path}:" + raw.decode()), signature):
                return token, ticket
        return None

    def device_request(self, authorization, client, registering, body, study=None):
        kind, _, token = authorization.partition(" ")
        if kind != "Bearer" or not TOKEN.fullmatch(token):
            return 401, None
        if not isinstance(client, str) or not NONCE.fullmatch(client):
            raise ValueError("Invalid client id")
        with self.lock:
            key = self.by_digest.get(digest(token))
            if key is None:
                return 401, None
            entry = self.entries[key]
            existing = entry.get("client")
            if existing is not None and existing != client:
                return 409, None
            if existing is None:
                if not registering:
                    return 412, None
                updated = dict(entry, client=client)
                self.save([updated if k == key else e for k, e in self.entries.items()])
                self.entries[key] = updated
            if registering:
                return 200, {"paired": True, "name": entry["name"]}
            if study:
                return self.learning_request(key, study, body)
            result = self.controllers[key].poll(body)
            if "command" in result:
                entry_cmd = self.controllers[key].history_entry(result["command"]["id"])
                if entry_cmd and entry_cmd.get("reason") == "vocabulary":
                    result["command"]["reward"] = True
            if self.relay:
                version = (body.get("platform", "android"), body.get("client_version") or body.get("apk_version"))
                if self.versions.get(key) != version:
                    self.versions[key] = version
                    if self.relay.registry:
                        self.relay.request_sync()
                name = entry["name"]
                if name.isascii() and digest(name) in self.by_digest:
                    name = None
                self.relay.offer(key, body, result, name=name)
                self.relay.offer_usage(key, body, self.controllers[key], name=name)
            wallet = {} if body.get("platform") == "windows" else self.wallet(key)
            return 200, dict(result, device_name=entry["name"], **wallet)

    @staticmethod
    def study_enabled(state):
        return state.get("enabled", bool(state.get("units", [])))

    @staticmethod
    def apply_event(progress, event):
        word = event["word_id"]
        day = int((event["at"] + 25200) // 86400)
        row = progress.setdefault(word, dict(level=0, due=day, seen=day, first_seen=event["at"]))
        kind = event["kind"]
        correct = event["correct"]
        counter = "correct" if correct else "wrong"
        row[counter] = row.get(counter, 0) + 1
        if correct and kind != "recall":
            skill = "spelling" if kind in ("letters", "missing") else "meaning_correct"
            row[skill] = row.get(skill, 0) + 1
            if day >= row["due"] and row.get("promoted") != day:
                cap = 5 if row.get("meaning_correct") and row.get("spelling") else 4
                row["level"] = min(cap, row["level"] + 1)
                row["promoted"] = day
                row["due"] = day + INTERVALS[row["level"]]
        elif not correct:
            row["level"] = max(0, row["level"]-1)
            row["due"] = day+1
        elif row["due"] <= day:
            row["due"] = day+1
        row.update(seen=day, last_review=event["at"])

    def record(self, profile, lesson, answers, now, day):
        score = 0
        for q, (word, expected), value in zip(lesson["questions"], lesson["answers"], answers):
            correct = expected.casefold() == value.strip().casefold()
            event = dict(event_id=secrets.token_hex(16), round_id=lesson["id"], word_id=word,
                         kind=q["kind"], correct=correct, at=int(now))
            self.apply_event(profile["progress"], event)
            profile["events"].append(event)
            score += correct
        return score

    def learner(self, key):
        return next((i for i, p in self.profiles.items() if key in p["devices"]), None)

    def draft_path(self, ident):
        return self.profile_path.with_name("draft-" + ident + ".json")

    def commit_profile(self, ident, profile):
        updated = {**self.profiles, ident: profile}
        write_atomic(self.profile_path, updated)
        self.profiles = updated

    def day(self):
        return int(((self.clock or time.time)() + 25200) // 86400)

    def funds(self, ident, day=None):
        profile = self.profiles[ident]
        if day is None:
            day = self.day()
        earned = profile["earned"] if profile.get("day") == day else 0
        # Each debit lives in the same atomic snapshot as its device command.
        spent = sum(t["minutes"] for c in self.controllers.values()
                    for t in c.learning.get("debits", {}).values()
                    if t["day"] == day and t["learner_id"] == ident)
        return dict(used=earned, balance=max(0, earned - spent))

    def wallet(self, key, day=None):
        ident = self.learner(key)
        if not ident or not self.study_enabled(self.controllers[key].learning):
            return {}
        return dict(learner_id=ident, **self.funds(ident, day))

    @staticmethod
    def daily_study(profile, day):
        saved = profile.get("daily_study")
        if saved is not None and saved["day"] == day:
            return saved
        daily = {"day": day, "rounds": 0, "words": {}}
        if saved is not None:
            return daily

        # Upgrade profiles in place without counting restored historical practice as new attempts.
        events = []
        for event in reversed(profile["events"]):
            if (event["at"] + 25200) // 86400 < day:
                break
            events.append(event)
        rounds = {}
        for event in reversed(events):
            rounds.setdefault(event["round_id"], []).append(event)
        for items in rounds.values():
            daily["rounds"] += 1
            words = set()
            for event in items:
                word = event["word_id"]
                if word not in words:
                    words.add(word)
                    DeviceRegistry.note_daily_word(daily, word, event["kind"], event["correct"], True)
        for word, progress in profile["progress"].items():
            if progress["seen"] == day and word not in daily["words"]:
                daily["words"][word] = {"count": 1, "wrong": False, "repeat_after": daily["rounds"] + 1}
        return daily

    @staticmethod
    def note_daily_word(daily, word, kind, correct, completed):
        row = daily["words"].setdefault(word, {"count": 0})
        row["count"] += 1
        row["wrong"] = not correct
        row["repeat_after"] = daily["rounds"] + 1
        if completed:
            row["assessed"] = True
            if row["count"] >= 2:
                row["reviewed"] = True
            elif kind != "recall":
                row["first_correct"] = correct

    def settle_study_day(self, profile, lesson, answers, day, completed):
        daily = copy.deepcopy(self.daily_study(profile, day))
        if completed:
            daily["rounds"] += 1
        answer_days = lesson.get("draft_day", [])
        for index, (question, (word, expected), value) in enumerate(
                zip(lesson["questions"], lesson["answers"], answers)):
            answer_day = answer_days[index] if index < len(answer_days) else lesson.get("opened_day", day)
            if not lesson.get("interactive") or answer_day == day:
                correct = expected.casefold() == value.strip().casefold()
                self.note_daily_word(daily, word, question["kind"], correct, completed)
        profile["daily_study"] = daily

    def today_study_stats(self, profile):
        daily = self.daily_study(profile, self.day())
        rows = list(daily["words"].values())
        first = [row["first_correct"] for row in rows if "first_correct" in row]
        return dict(rounds=daily["rounds"], assessed=sum(bool(row.get("assessed")) for row in rows),
                    reviewed=sum(bool(row.get("reviewed")) for row in rows),
                    first_correct=sum(first), first_total=len(first))

    def stats(self, profile, words):
        progress = profile["progress"]
        rows = [progress[w] for w in words if w in progress]
        day = self.day()
        return dict(total=len(words), seen=len(rows), unseen=len(words)-len(rows),
                    weak=sum(r["level"] <= 0 for r in rows),
                    learning=sum(0 < r["level"] < 5 for r in rows),
                    mastered=sum(r["level"] == 5 for r in rows),
                    due=sum(r["due"] <= day for r in rows))

    def study_summary(self, controller):
        state = controller.learning
        key = next(k for k, c in self.controllers.items() if c is controller)
        ident = self.learner(key)
        profile = self.profiles.get(ident, {})
        banks = {}
        for bank, words in self.study.banks.items():
            if profile:
                banks[bank] = self.stats(profile, words)
            else:
                old = state.get("progress" if bank == "young" else "b1_progress", {})
                banks[bank] = dict(total=len(words), seen=sum(w in old for w in words),
                                   mastered=sum(old.get(w, {}).get("level", -1) >= 4 for w in words))
        return dict(study_enabled=self.study_enabled(state), learner_id=ident,
                    study_bank=profile.get("bank", state.get("bank", "young")), study_progress=banks)

    def cancel(self, profile, key=None, *, day=None):
        lesson = profile.get("lesson")
        if lesson and (key is None or lesson["device"] == key):
            self.settle_study_day(profile, lesson, lesson.get("draft", []), self.day() if day is None else day, False)
            profile.setdefault("incomplete", []).append(lesson["id"])
            del profile["lesson"]

    def profile_request(self, body):
        with self.lock:
            action = body["action"]
            if action == "list":
                return [dict(id=i, name=p["name"], bank=p["bank"], devices=p["devices"],
                             mastered=self.stats(p, self.study.banks.get(p["bank"], {}))["mastered"],
                             **self.funds(i)) for i, p in self.profiles.items()]
            ident = body.get("learner_id")
            if action == "create":
                ident = secrets.token_hex(16)
                profile = dict(devices=[], bank="young", progress={}, results={}, events=[])
            else:
                if action == "assign" and ident == "" and isinstance(body.get("device"), str):
                    ident = self.learner(body["device"])
                    body = dict(body, detach=True)
                if not isinstance(ident, str) or ident not in self.profiles:
                    raise ValueError()
                profile = self.profiles[ident]
                if action not in ("stats", "export", "preview"):
                    profile = copy.deepcopy(profile)
            if action in ("create", "rename"):
                name = body["name"]
                if not isinstance(name, str) or not 1 <= len(name.strip()) <= 32:
                    raise ValueError()
                profile["name"] = name.strip()
            elif action == "bank":
                bank = body.get("bank")
                if not isinstance(bank, str) or bank not in self.study.banks:
                    raise ValueError()
                if profile["bank"] != bank:
                    self.cancel(profile)
                    profile["bank"] = bank
            elif action == "stats":
                groups = {**self.study.banks, "all": self.study.words.keys() | profile["progress"].keys()}
                for level in set(self.study.levels.values()):
                    groups.setdefault(level, {w for w, l in self.study.levels.items() if l == level})
                result = {k: self.stats(profile, v) for k, v in groups.items()}
                result["all"]["today"] = self.today_study_stats(profile)
                return result
            elif action in ("assign", "migrate"):
                key = body["device"]
                if not isinstance(key, str) or key not in self.controllers:
                    raise ValueError()
                c = self.controllers[key]
                with c.lock:
                    report = c.report or {}
                    if report.get("platform") == "windows":
                        raise ValueError("invalid_request")
                    if action == "assign":
                        updated = copy.deepcopy(self.profiles)
                        for item in updated.values():
                            if key in item["devices"]:
                                item["devices"].remove(key)
                                self.cancel(item, key)
                        if not body.get("detach"):
                            updated[ident]["devices"].append(key)
                        write_atomic(self.profile_path, updated)
                        self.profiles = updated
                        return dict(id=ident)
                    c.check_storage()
                    if c.pending:
                        raise ValueError("device_pending")
                    if not report or c.clock()-report["seen"] > 240:
                        raise ValueError("device_offline")
                    if report.get("stage") != "locked":
                        raise ValueError("device_locked_required")
                    if key not in profile["devices"] or body.get("confirm") is not True:
                        raise ValueError()
                    for field in ("progress", "b1_progress"):
                        for word, old in c.learning.get(field, {}).items():
                            row = profile["progress"].get(word)
                            if not row or old["seen"] > row["seen"]:
                                profile["progress"][word] = dict(old, level=max(0, old["level"]))
                                profile.setdefault("legacy", {})[word] = {k: profile["progress"][word][k] for k in ("level", "seen", "due")}
                            elif old["seen"] == row["seen"]:
                                row["due"] = min(row["due"], old["due"])
                                if word in profile.get("legacy", {}):
                                    profile["legacy"][word]["due"] = row["due"]
                    write_atomic(self.profile_path.with_suffix(".bak"), self.profiles)
            else:
                return self.transfer(action, ident, profile, body)
            self.commit_profile(ident, profile)
            return dict(id=ident)

    def set_learning(self, key, enabled, bank="young"):
        if type(enabled) is not bool or not isinstance(bank, str) or bank not in self.study.banks:
            raise ValueError("Invalid study setting")
        with self.lock:
            controller = self.controllers.get(key)
            if controller is None:
                return None
            with controller.lock:
                controller.check_storage()
                ident = self.learner(key)
                if ident:
                    profile = copy.deepcopy(self.profiles[ident])
                    if profile["bank"] != bank:
                        self.cancel(profile)
                        profile["bank"] = bank
                    elif not enabled:
                        self.cancel(profile, key)
                    self.commit_profile(ident, profile)
                if not enabled or controller.learning.get("bank") != bank:
                    controller.learning.pop("lesson", None)
                controller.learning.update(bank=bank, enabled=enabled)
                controller.learning.pop("units", None)
                controller.save()
            return self.study_summary(controller)

    def transfer(self, action, ident, profile, body):
        if action == "export":
            fmt, scope = body["format"], body["scope"]
            if fmt not in ("JSON", "CSV", "TSV") or scope not in ("all", "mastered", "due"):
                raise ValueError()
            day = self.day()
            rows = []
            for w, r in profile["progress"].items():
                if scope == "mastered" and r["level"] != 5:
                    continue
                if scope == "due" and r["level"] > 0 and r["due"] > day:
                    continue
                levels = [self.study.levels.get(w, "")]
                if w in self.study.b1 and "b1" not in levels:
                    levels.append("b1")
                rows.append(dict(word_id=w, word=w, meaning=self.study.details.get(w, ""),
                                 pos=self.study.pos.get(w, ""), levels=levels, rank=r["level"],
                                 senses=[dict(sense_id=w+"-"+code, pos=code, meaning=gloss)
                                         for code, gloss in self.study.senses.get(w, {}).items()],
                                 legacy=profile.get("legacy", {}).get(w),
                                 next_review=r["due"], interval_days=INTERVALS[r["level"]],
                                 **{k: r.get(k) for k in ("first_seen", "last_review", "meaning_correct",
                                                          "spelling", "correct", "wrong")}))
            if fmt == "JSON":
                words = {r["word_id"] for r in rows}
                return dict(schema_version=1, algorithm_version="srs-1",
                            catalog_version=self.study.version, export_id=secrets.token_hex(16),
                            exported_at=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                            profile=dict(name=profile["name"], bank=profile["bank"]), words=rows,
                            events=[e for e in profile["events"] if e["word_id"] in words])
            stream = io.StringIO()
            writer = csv.writer(stream, delimiter="," if fmt == "CSV" else "\t")
            fields = ["word", "meaning"]
            if fmt == "CSV":
                fields += ["pos", "rank", "correct", "wrong", "next_review"]
                writer.writerow(fields)
            for row in rows:
                writer.writerow(["'"+v if isinstance(v, str) and v.lstrip().startswith(("=", "+", "-", "@"))
                                 else v for v in (row[k] for k in fields)])
            return dict(text=stream.getvalue())
        if action not in ("preview", "import"):
            raise ValueError()
        data = body["data"]
        if (not isinstance(data, dict) or set(data) != {"schema_version", "algorithm_version",
                "catalog_version", "export_id", "exported_at", "profile", "words", "events"}
                or type(data["schema_version"]) is not int or data["schema_version"] != 1
                or data["algorithm_version"] != "srs-1" or not isinstance(data["words"], list)
                or not isinstance(data["events"], list) or len(data["events"]) > 40000
                or len(data["words"]) > len(self.study.words)
                or not isinstance(data["export_id"], str) or not NONCE.fullmatch(data["export_id"])):
            raise ValueError()
        source = data["profile"]
        if (not isinstance(source, dict) or set(source) != {"name", "bank"}
                or not isinstance(source["name"], str) or not 1 <= len(source["name"]) <= 32
                or not isinstance(source["bank"], str) or len(source["bank"]) > 32
                or not isinstance(data["catalog_version"], str)
                or not re.fullmatch("[a-f0-9]{64}", data["catalog_version"])
                or not isinstance(data["exported_at"], str)
                or datetime.datetime.fromisoformat(data["exported_at"]).utcoffset() != datetime.timedelta()):
            raise ValueError()
        words = set()
        affected = set()
        for row in data["words"]:
            if (not isinstance(row, dict) or not isinstance(row["word_id"], str)
                    or row["word_id"] not in self.study.words or row["word_id"] in words
                    or row["word_id"] != row["word"] or type(row["rank"]) is not int
                    or not 0 <= row["rank"] <= 5):
                raise ValueError()
            w = row["word_id"]
            words.add(w)
            if (not isinstance(row["meaning"], str) or len(row["meaning"]) > 120
                    or not isinstance(row["pos"], str) or len(row["pos"]) > 256
                    or not isinstance(row["levels"], list) or any(not isinstance(v, str)
                        or len(v) > 32 for v in row["levels"])
                    or any(row.get(k) is not None and (type(row[k]) is not int or row[k] < 0)
                           for k in ("next_review", "interval_days", "first_seen", "last_review",
                                     "meaning_correct", "spelling", "correct", "wrong"))):
                raise ValueError()
            old = row.get("legacy")
            if old is not None:
                if (not isinstance(old, dict) or set(old) != {"level", "seen", "due"}
                        or any(type(v) is not int for v in old.values()) or not 0 <= old["level"] <= 5
                        or not 0 <= old["seen"] <= self.day() or not 0 <= old["due"] <= self.day()+60):
                    raise ValueError()
                if w not in profile["progress"]:
                    affected.add(w)
                    if action == "import":
                        profile.setdefault("legacy", {})[w] = old.copy()
        known = {e["event_id"]: e for e in profile["events"]}
        before = len(known)
        for event in data["events"]:
            if (not isinstance(event, dict) or set(event) != {"event_id", "round_id", "word_id",
                    "kind", "correct", "at"} or event["kind"] not in KINDS + ("meaning",)
                    or any(not isinstance(event[k], str) or not NONCE.fullmatch(event[k])
                           for k in ("event_id", "round_id"))
                    or not isinstance(event["word_id"], str) or event["word_id"] not in words
                    or type(event["correct"]) is not bool or type(event["at"]) is not int
                    or not 0 <= event["at"] <= (self.clock or time.time)()):
                raise ValueError()
            eid = event["event_id"]
            if eid in known:
                if known[eid] != event:
                    raise ValueError()
                continue
            affected.add(event["word_id"])
            known[eid] = event
        if action == "import":
            if body.get("confirm") is not True:
                raise ValueError()
            profile["events"] = sorted(known.values(), key=lambda e: e["at"])
            for w in affected:
                if w not in profile.get("legacy", {}):
                    profile["progress"].pop(w, None)
                else:
                    profile["progress"][w] = profile["legacy"][w].copy()
            for event in profile["events"]:
                if event["word_id"] in affected:
                    self.apply_event(profile["progress"], event)
            write_atomic(self.profile_path.with_suffix(".bak"), self.profiles)
            self.commit_profile(ident, profile)
        return dict(words=len(affected), events=len(known)-before)

    def consume(self, c, key, ident, body):
        request = body.get("request_id")
        amount = body.get("minutes")
        if (body.get("learner_id") != ident or not isinstance(request, str)
                or not NONCE.fullmatch(request) or type(amount) is not int
                or amount not in range(5, 31, 5)):
            raise ValueError()
        for other in self.controllers.values():
            other.check_storage()
            prior = other.learning.get("debits", {}).get(request)
            if prior:
                if other is not c or prior["learner_id"] != ident or prior["minutes"] != amount:
                    raise ValueError()
                return prior
        report = c.report or {}
        day = self.day()
        if (c.pending or report.get("platform") == "windows" or report.get("stage") != "locked" or c.clock()-report["seen"] > 240
                or amount > self.funds(ident, day)["balance"]):
            return dict(message="Không đủ thời gian", **self.wallet(key))
        receipt = dict(learner_id=ident, device=key, minutes=amount, day=day,
                       command_id=c.sequence+1, request_id=request)
        c.learning.setdefault("debits", {})[request] = receipt
        try:
            c.issue(amount, reason="vocabulary")
        except OSError:
            del c.learning["debits"][request]
            raise
        return receipt

    def learning_request(self, key, action, body):
        c = self.controllers[key]
        with c.lock:
            c.check_storage()
            ident = self.learner(key)
            if not ident or not self.study_enabled(c.learning) or (c.report or {}).get("platform") == "windows":
                return 200, dict(message="Chưa có dữ liệu")
            if action == "consume":
                return 200, self.consume(c, key, ident, body)
            now = c.clock()
            day = int((now + 25200) // 86400)
            wallet = self.wallet(key, day)
            if action == "wallet":
                return 200, wallet
            profile = self.profiles[ident].copy()
            if action == "submit":
                profile["events"] = profile["events"].copy()
                profile["results"] = profile["results"].copy()
                profile["progress"] = copy.deepcopy(profile["progress"])
            if "incomplete" in profile:
                profile["incomplete"] = profile["incomplete"].copy()
            lesson = copy.deepcopy(profile.get("lesson"))
            if lesson:
                profile["lesson"] = lesson
            if action == "start":
                interactive = body.get("feedback") is True
                writing_prompts = interactive and body.get("writing_prompts") is True
                young_art = writing_prompts and body.get("young_art_v1") is True
                # A downgraded client cannot display a full-word prompt in a saved round.
                # Never overwrite the draft just because the app can't currently render it.
                if (lesson and lesson["device"] == key and body.get("new") is not True
                        and any((not writing_prompts and q.get("prompt_mode") in ("picture", "vi"))
                                or (not young_art and (q.get("prompt_mode") == "context" or
                                    any(Learning.YOUNG_ART.fullmatch(path) for path in
                                        q.get("options", []) + [q.get("image", "")] if isinstance(path, str))))
                                for q in lesson.get("questions", []))):
                    return 200, dict(message="Cập nhật ứng dụng để tiếp tục lượt học này.")
                if (not lesson or lesson["device"] != key or body.get("new") is True
                        or lesson.get("interactive", False) != interactive):
                    self.cancel(profile, day=day)
                    profile["daily_study"] = self.daily_study(profile, day)
                    try:
                        lesson = self.study.lesson(profile["progress"], now, profile["bank"],
                                                   interactive, profile["daily_study"],
                                                   writing_prompts=writing_prompts, young_art=young_art)
                    except DailyStudyLimit as error:
                        self.commit_profile(ident, profile)
                        return 200, dict(message=str(error))
                    except ValueError:
                        self.commit_profile(ident, profile)
                        return 200, dict(message="Chưa có dữ liệu")
                    lesson.update(interactive=interactive, draft=[], draft_day=[], opened_day=day)
                    lesson.update(device=key, sequence=c.sequence)
                    profile["lesson"] = lesson
                    self.commit_profile(ident, profile)
                return 200, dict(id=lesson["id"], bank=profile["bank"], questions=lesson["questions"],
                                 draft=lesson.get("draft", []),
                                 marks=[v.strip().casefold() == expected.casefold()
                                        for v, (_, expected) in zip(lesson.get("draft", []), lesson["answers"])],
                                 **wallet)
            rid = body.get("id")
            if not isinstance(rid, str):
                raise ValueError()
            prior = profile["results"].get(rid)
            if prior and prior["device"] == key:
                return 200, prior["result"]
            if not lesson or rid != lesson["id"] or lesson["device"] != key:
                return 200, dict(message="Chưa có dữ liệu")
            if action == "cancel":
                self.cancel(profile, key, day=day)
                self.commit_profile(ident, profile)
                return 200, {}
            if action == "answer":
                index, value = body["index"], body["value"]
                draft = lesson["draft"]
                if (not lesson["interactive"] or type(index) is not int or not 0 <= index < 10
                        or index > len(draft) or not isinstance(value, str) or len(value) > 128):
                    raise ValueError()
                if index == len(draft):
                    answer_days = lesson.setdefault("draft_day", [lesson.get("opened_day", day)] * len(draft))
                    draft.append(value)
                    answer_days.append(day)
                    # Keep per-answer writes independent of accumulated learning history.
                    write_atomic(self.draft_path(ident), dict(id=rid, draft=draft, draft_day=answer_days))
                    self.profiles[ident] = profile
                word, expected = lesson["answers"][index]
                return 200, dict(word=word, value=draft[index], meaning=lesson["meanings"].get(word, ""),
                                 pos=lesson["pos"].get(word, ""),
                                 correct=draft[index].strip().casefold() == expected.casefold(),
                                 expected=expected)
            answers = body.get("answers")
            if lesson.get("interactive") and lesson["draft"] != answers:
                raise ValueError()
            if not isinstance(answers, list) or len(answers) != 10 or any(
                    not isinstance(value, str) or len(value) > 128 for value in answers):
                raise ValueError("Invalid answers")
            self.settle_study_day(profile, lesson, answers, day, True)
            score = self.record(profile, lesson, answers, now, day)
            reward = 5 if score >= 8 and wallet["used"] < 30 else 0
            profile.update(day=day, earned=wallet["used"]+reward)
            result = dict(score=score, reward=reward, used=profile["earned"], learner_id=ident,
                          balance=wallet["balance"]+reward, review=lesson["meanings"], pos=lesson["pos"])
            if lesson.get("interactive"):
                result["review_items"] = [
                    dict(word=word, meaning=lesson["meanings"].get(word, ""),
                         correct=value.strip().casefold() == expected.casefold(),
                         unknown=not value.strip())
                    for value, (word, expected) in zip(answers, lesson["answers"])]
            profile["results"][rid] = dict(device=key, result=result)
            del profile["lesson"]
            self.commit_profile(ident, profile)
            return 200, result

    def history(self):
        with self.lock:
            devices = [(key, entry["name"], self.controllers[key]) for key, entry in self.entries.items()]
        records = [dict(row, device=key, name=name)
                   for key, name, controller in devices for row in controller.status()["history"]]
        return sorted(records, key=lambda row: row["created"], reverse=True)

    def all_controllers(self):
        with self.lock:
            return tuple(self.controllers.values())


class GoogleRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        # ContentService returns a one-time GET URL. Never resend the signed POST.
        if code not in (302, 303) or not newurl.startswith("https://script.googleusercontent.com/"):
            raise ValueError("Unexpected Web App redirect")
        return urllib.request.Request(newurl)


class ErrorRelay:
    """One volatile delivery per paired device. Clients retain unconfirmed reports."""
    codes = {"network", "pairing", "accessibility_disconnect", "overlay_attach", "overlay_resize",
             "ota_check", "ota_download", "ota_install", "process_exit", "timer_restore"}

    def __init__(self, url, secret="", *, start=True):
        if not re.fullmatch(r"https://script\.google\.com/macros/s/[A-Za-z0-9_-]+/exec", url) or not isinstance(secret, str) or 0 < len(secret) < 32:
            raise ValueError("Invalid Web App configuration")
        self.url, self.secret = url, secret.encode()
        self.lock = threading.Lock()
        self.jobs = queue.Queue(100)
        self.pending = set()
        self.confirmed = {}
        self.dirty = {}
        self.next_usage = {}
        self.retry_at = 0
        self.failures = 0
        self.closed = threading.Event()
        self.last_result = None
        self.tested = None
        self.registry = None
        self.wake = threading.Event()
        self.replay = False
        self.progress = dict(active=False, devices=0, total=0, runs=0, available=0)
        if start:
            self.start()

    def start(self):
        threading.Thread(target=self.run, daemon=True).start()

    def attach(self, registry):
        self.registry = registry
        self.request_sync(True)
        threading.Thread(target=self.sync_loop, daemon=True).start()

    def request_sync(self, history=False):
        with self.lock:
            self.replay |= history
            self.wake.set()
            self.progress["active"] = True

    def sync_loop(self):
        # Independent of client polling. Never hold a registry lock during HTTP.
        while not self.closed.is_set():
            self.wake.wait(6 * 3600)
            if self.closed.is_set():
                return
            with self.lock:
                self.wake.clear()
                history, self.replay = self.replay, False
            self.sync_pass(history)
            with self.lock:
                self.progress["active"] = self.wake.is_set()
                if not self.closed.is_set():
                    self.progress["completed"] = time.time()

    def sync_pass(self, history):
        with self.registry.lock:
            controllers = list(self.registry.controllers.items())
        runs = {}
        if history:
            for key, controller in controllers:
                with controller.lock:
                    runs[key] = [run for run, data in controller.usage.items() if data.get("apps")]
        with self.lock:
            self.progress.update(active=True, devices=0, total=len(controllers), error=None)
            if history:
                self.progress.update(runs=0, skipped=0, available=sum(map(len, runs.values())))
        # Send names first, even for machines that have never reported usage.
        for key, _ in controllers:
            if not self.sync_batch(key, []):
                return
        for key, controller in controllers:
            batch = []
            for run in runs.get(key, []):
                snapshot = controller.usage_snapshot(run)
                if not snapshot:
                    with self.lock:
                        self.progress["skipped"] += 1
                    continue
                item = dict(snapshot, id=run)
                # Bound both Apps Script execution time and the escaped envelope.
                if batch and (len(batch) >= 5 or
                              len(json.dumps(json.dumps(batch + [item]))) > 94000):
                    if not self.sync_batch(key, batch):
                        return
                    batch = []
                batch.append(item)
            if batch and not self.sync_batch(key, batch):
                return

    def sync_batch(self, key, batch):
        delay = 10
        while not self.closed.is_set():
            with self.registry.lock:
                name = self.registry.entries[key]["name"]
                if name.isascii() and digest(name) in self.registry.by_digest:
                    name = ""
                controller = self.registry.controllers[key]
                with controller.lock:
                    report = controller.report or {}
            event = dict(code="sync", device=key, name=name, id=secrets.token_hex(16),
                         at=int(time.time()*1000), detail=0, history=batch,
                         seen=int(report.get("seen", 0)*1000),
                         platform=report.get("platform") or "unknown",
                         version=report.get("apk_version") or "unknown")
            if self.closed.is_set():
                return False
            issue = self.send(event)
            with self.lock:
                self.progress["error"] = issue
                if not issue:
                    self.progress["runs" if batch else "devices"] += len(batch) or 1
            if not issue:
                return not self.closed.wait(0.5)
            # Isolate bad historical rows so other devices can still finish.
            if batch and issue == "rejected" and delay >= 40:
                if len(batch) > 1:
                    return all(self.sync_batch(key, [row]) for row in batch)
                with self.lock:
                    self.progress["skipped"] += 1
                    self.progress["error"] = None
                return True
            if self.closed.wait(delay):
                return False
            delay = min(600, delay * 2)
        return False

    def stop(self):
        self.closed.set()
        self.wake.set()
        try:
            self.jobs.put_nowait(None)
        except queue.Full:
            pass

    def offer(self, device, body, result, *, name=None):
        event = body.get("diagnostic")
        if not isinstance(event, dict):
            return
        uid, code, at, detail = (event.get(k) for k in ("id", "code", "at", "detail"))
        if not (isinstance(uid, str) and NONCE.fullmatch(uid) and isinstance(code, str)
                and code in self.codes and type(at) is int and 0 < at < 10**13
                and type(detail) is int and -100 <= detail <= 65535):
            return
        if code == "network":
            result["diagnostic_ack"] = uid
            return
        context = {k: event[k] for k in ("interactive", "running", "service") if type(event.get(k)) is bool}
        if type(event.get("os")) is int and 0 < event["os"] < 1000000:
            context["os"] = event["os"]
        with self.lock:
            if self.confirmed.get(device) == uid:
                result["diagnostic_ack"] = uid
            elif device not in self.pending and not self.jobs.full() and time.monotonic() >= self.retry_at:
                self.pending.add(device)
                self.jobs.put_nowait(dict(context, device=device, id=uid, code=code, at=at, detail=detail,
                                           platform=body.get("platform", "android"), **({"name": name, "seen": int(time.time()*1000)} if name else {}),
                                           version=body.get("client_version") or body.get("apk_version") or "unknown"))

    def offer_usage(self, device, body, controller, *, name=None):
        # Keep only run identifiers while offline. Re-read cumulative totals on retry.
        with self.lock:
            runs = self.dirty.setdefault(device, {})
            for _, run, _, _, _ in body.get("usage_samples", []):
                runs[run] = True
            while len(runs) > 100:
                del runs[next(iter(runs))]
            now = time.monotonic()
            if device in self.pending or self.jobs.full() or now < self.retry_at:
                return
            if (body["stage"] == "running" and not body.get("paused") and len(runs) == 1
                    and now < self.next_usage.get(device, 0)):
                return
            while runs:
                run = next(iter(runs))
                snapshot = controller.usage_snapshot(run)
                del runs[run]
                if not snapshot:
                    continue
                self.pending.add(device)
                self.next_usage[device] = now + 120
                self.jobs.put_nowait(dict(snapshot, id=run, device=device, code="usage",
                    platform=body.get("platform", "android"), **({"name": name, "seen": int(time.time()*1000)} if name else {}),
                    version=body.get("client_version") or body.get("apk_version") or "unknown"))
                break

    def deliver(self, event):
        payload = json.dumps(dict(event, sent=int(time.time())), separators=(",", ":"))
        envelope = {"payload": payload}
        if self.secret:
            envelope["signature"] = hmac.new(self.secret, payload.encode(), "sha256").hexdigest()
        data = json.dumps(envelope).encode()
        request = urllib.request.Request(self.url, data, {"Content-Type": "application/json"})
        with urllib.request.build_opener(GoogleRedirect()).open(request, timeout=10) as response:
            return json.loads(response.read(512)) == {"ack": event["id"]}

    def send(self, event):
        try:
            return None if self.deliver(event) else "rejected"
        except urllib.error.HTTPError as exc:
            return "access" if exc.code in (401, 403) else "http_" + str(exc.code)
        except (OSError, http.client.HTTPException):
            return "network"
        except ValueError:
            return "response"

    def run(self):
        while not self.closed.is_set():
            event = self.jobs.get()
            if event is None or self.closed.wait(max(0, self.retry_at - time.monotonic())):
                self.jobs.task_done()
                return
            device = event["device"]
            issue = self.send(event)
            ok = issue is None
            with self.lock:
                self.last_result = dict(at=time.time(), kind=event["code"], error=issue)
                self.pending.discard(device)
                if ok:
                    if event["code"] != "usage":
                        self.confirmed[device] = event["id"]
                    self.failures = 0
                else:
                    if event["code"] == "usage":
                        self.dirty[device][event["id"]] = True
                    self.failures = min(6, self.failures + 1)
                    self.retry_at = time.monotonic() + 5 * 2**self.failures
                    if self.failures == 1:
                        logging.warning("Google Web App unavailable or acknowledgement invalid")
            self.jobs.task_done()
            del event
