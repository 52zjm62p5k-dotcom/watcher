"""Generates the Crawler sounds with ElevenLabs and puts them into the mod.

Setup (once):  pip install requests     and install ffmpeg (ffmpeg.org)
API key:       set it as an environment variable, never inside the mod:
               Windows (cmd):  setx ELEVENLABS_API_KEY "your key"   (then reopen cmd)
Run:           python tools/generate_sounds.py
Sounds that were already generated (tools/raw/*.wav) are NOT generated again.
Delete a file from tools/raw to get a new version of it.
"""
import os, subprocess, sys
import requests

KEY = os.environ.get("ELEVENLABS_API_KEY")
if not KEY:
    sys.exit("Set the ELEVENLABS_API_KEY environment variable first.")

OUT = os.path.join("src", "main", "resources", "assets", "crawler", "sounds")
RAW = os.path.join("tools", "raw")
os.makedirs(OUT, exist_ok=True)
os.makedirs(RAW, exist_ok=True)

STYLE = " Original creature sound, dark horror, inhuman, not a zombie, not a human voice, no music, dry close recording."
SOUNDS = {
    "breath": (3.2, [
        "Heavy low unpleasant breathing of a huge creature right next to the microphone, wet rattling wheeze, deep sub-bass vibration.",
        "Slow rasping inhale and exhale of a starving creature, hollow throat rattle, quiet low growl underneath.",
        "Deep labored breathing with strange clicking vibrations in the throat, long slow exhale."]),
    "crawl": (0.8, [
        "Heavy dull thud of a limb hitting a stone floor followed by a short scraping of claws, uneven rhythm.",
        "Two uneven muffled thumps of a large four-legged creature crawling on concrete, claws dragging.",
        "Dull knuckle thud on the ground and a rough scratch, a creature crawling slowly."]),
    "wall": (1.4, [
        "Long scratching of claws on a stone wall with dull limb impacts and a creaking sound.",
        "Rough scraping of claws on a ceiling, creaking and slow crawling, unpleasant squeak.",
        "Rapid claw scratching on bricks with muffled thumps, creature climbing a wall."]),
    "detect": (1.2, [
        "Short sharp creepy screech turning into a low inhuman roar, sudden.",
        "Sudden hiss and a deep inhuman rumbling growl, short and shocking."]),
    "chase": (1.6, [
        "Constant heavy fast breathing of a hunting creature, panting, close, tense.",
        "Fast raspy panting with a short low growl at the end, running predator."]),
    "growl": (1.2, [
        "Short low guttural growl of a monster, throaty, rattling.",
        "Quiet menacing sub-bass growl with a rasp.",
        "Brief angry snarl, low and wet."]),
    "dash": (0.7, [
        "Sharp burst of acceleration, short air whoosh with a scrape of claws.",
        "Sudden fast whoosh of a creature lunging, short."]),
    "dash_land": (0.6, ["Heavy dull impact of a large body landing on the ground, short thud with a scrape."]),
    "roar": (2.4, [
        "Loud aggressive very low roar of an unknown creature, deep, long, trembling, builds up and cuts off.",
        "Deep sub-bass inhuman roar with a rattling vibration, slow start, menacing."]),
    "attack": (1.2, [
        "Short furious roar with a violent swipe of limbs, aggressive.",
        "Sharp aggressive screech and a heavy swing, quick."]),
    "swipe": (0.5, [
        "Fast air swipe of clawed limbs, sharp whoosh.",
        "Quick slash through the air with a faint claw scrape."]),
    "hit": (0.6, [
        "Wet heavy impact of claws hitting flesh, short thud.",
        "Dull meaty strike with a tearing squelch, short."]),
    "search": (1.8, [
        "Quiet raspy breathing with a few low growls, head turning, dragging movement.",
        "Soft hoarse sniffing and a quiet rumbling growl, creature looking for prey."]),
    "lost": (1.2, [
        "Short displeased low snarl, frustrated, trailing off.",
        "Annoyed guttural grunt and a low rasping growl."]),
    "hurt": (0.8, [
        "Short pained screech of a monster, distorted, sharp.",
        "Brief hoarse cry of pain, low and rough."]),
}

for name, (dur, prompts) in SOUNDS.items():
    for i, prompt in enumerate(prompts, 1):
        base = f"{name}_{i}"
        wav = os.path.join(RAW, base + ".wav")
        if os.path.exists(wav):
            print("skip", base)
            continue
        print("generating", base)
        r = requests.post(
            "https://api.elevenlabs.io/v1/sound-generation",
            headers={"xi-api-key": KEY},
            json={"text": prompt + STYLE, "duration_seconds": dur, "prompt_influence": 0.5},
            timeout=120)
        r.raise_for_status()
        mp3 = os.path.join(RAW, base + ".mp3")
        open(mp3, "wb").write(r.content)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", mp3, wav], check=True)
        os.remove(mp3)
        # Minecraft needs mono .ogg for sounds that fade with distance
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-c:a", "libvorbis",
                        os.path.join(OUT, base + ".ogg")], check=True)
print("Done. Rebuild the mod.")
