"""Read-only compatibility probe; run with URL-free synthetic state and pinned catalog."""
import collections
import copy
import json
from pathlib import Path
import random
import sys
import tempfile

repo = Path(sys.argv[1]).resolve()
sys.path.insert(0, str(repo / "server"))
from devices import DeviceRegistry

rows = json.loads((repo / "learning/cambridge.json").read_bytes())
index = {r["word"]: r for r in rows}
fixture = ("sun", "inside", "heavy", "book", "cat", "boat", "cup", "dog", "shoe", "tree")
profiles = {
    "old": {},
    "previous": {"feedback": True, "writing_prompts": True},
    "future": {"feedback": True, "writing_prompts": True, "context_prompts": True},
}

def exercise(data, bank, cap):
    with tempfile.TemporaryDirectory() as folder:
        reg = DeviceRegistry(Path(folder) / "state.json", clock=lambda: 100000)
        reg.study.load(json.dumps(data))
        reg.study.banks[bank] = {w: reg.study.bank(bank)[w] for w in fixture}
        identity = reg.create("Tablet", "test-token")["id"]
        auth, client = "Bearer test-token", "a" * 32
        reg.device_request(auth, client, True, {})
        reg.set_learning(identity, True)
        reg.get(identity).report = {"stage": "locked", "seen": 100000}
        learner = reg.profile_request(dict(action="create", name="An"))["id"]
        reg.profile_request(dict(action="assign", learner_id=learner, device=identity))
        reg.profiles[learner]["bank"] = bank
        out = collections.Counter()
        for seed in range(32):
            # Each seed represents a fresh round and a complete 10-word fixture pool.
            reg.profiles[learner]["lesson"] = None
            reg.profiles[learner].pop("daily_study", None)
            random.seed(seed)
            status, payload = reg.device_request(auth, client, False, cap, "start")
            assert status == 200 and len(payload["questions"]) == 10, payload
            ans = reg.profiles[learner]["lesson"]["answers"]
            for q, (word, _) in zip(payload["questions"], ans):
                path = q.get("image")
                art = set(q.get("options", [])) | {path}
                test_paths = {"art/821.png", "art/99001.png"}
                if test_paths & art:
                    out["hint_image_referenced"] += 1
                    if q["kind"] in {"word_image", "image_word", "pairs"} or q.get("prompt_mode") == "picture":
                        out["hint_image_in_picture_only"] += 1
                if word == "sun" and q["kind"] in {"word_image", "image_word", "pairs"}:
                    out["sun_visual"] += 1
                if q.get("prompt_mode") == "context" or q.get("sentence"):
                    out["sentence_question"] += 1
        return out

baseline = copy.deepcopy(rows)
staging = copy.deepcopy(rows)
draft = {r["word"]: r for r in staging}
draft["inside"].pop("image")
draft["inside"]["context"] = dict(image="art/821.png", sentence="The duck is ___ the box, not outside.")
draft["heavy"]["context"] = dict(image="art/99001.png",
                                 sentence="The box weighs 30 kilos. It is too ___ for me to lift.")
for bank in ("young", "b1"):
    for name, capability in profiles.items():
        stock = exercise(baseline, bank, capability)
        staged = exercise(staging, bank, capability)
        assert stock["hint_image_in_picture_only"] > 0, (bank, name, stock)
        assert not staged["hint_image_referenced"] and staged["sun_visual"] > 0, (bank, name, staged)
        assert not staged["sentence_question"], (bank, name, staged)
        print(f"{bank}/{name}: stock context-as-picture={stock['hint_image_in_picture_only']}; "
              f"staged context image refs={staged['hint_image_referenced']}; "
              f"sun pictures={staged['sun_visual']}; sentence questions={staged['sentence_question']}")
