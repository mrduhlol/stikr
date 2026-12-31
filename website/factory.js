const story = document.querySelector("#factory");
const stage = story.querySelector(".stage");
const canvas = stage.querySelector("canvas");
const reduced = matchMedia("(prefers-reduced-motion: reduce)");
let scene;
let visible = false;
let loading = false;
let failed = false;
let frame = 0;

function fallback() {
  failed = true;
  canvas.hidden = true;
  scene?.dispose();
  scene = undefined;
}

async function load() {
  loading = true;
  try {
    const { loadFactory } = await import("./assets/scene.js");
    if (reduced.matches) return;
    scene = await loadFactory(canvas, "assets/stikr-press.glb", fallback);
    if (reduced.matches || failed) {
      scene.dispose();
      scene = undefined;
    } else {
      schedule();
    }
  } catch {
    fallback();
  } finally {
    loading = false;
  }
}

function draw() {
  frame = 0;
  if (!visible || reduced.matches || failed) return;
  if (!scene) {
    if (!loading) load();
    return;
  }
  const bounds = story.getBoundingClientRect();
  const distance = Math.max(1, bounds.height - stage.offsetHeight);
  const progress = Math.min(1, Math.max(0, -bounds.top / distance));
  try {
    scene.draw(progress, stage.clientWidth, stage.clientHeight);
    canvas.hidden = false;
  } catch {
    fallback();
  }
}

function schedule() {
  if (visible && !frame && !reduced.matches && !failed) frame = requestAnimationFrame(draw);
}

reduced.addEventListener("change", () => {
  if (reduced.matches) {
    canvas.hidden = true;
    scene?.dispose();
    scene = undefined;
  } else {
    schedule();
  }
});
new IntersectionObserver(([entry]) => {
  visible = entry.isIntersecting;
  schedule();
}).observe(story);
const resize = new ResizeObserver(schedule);
resize.observe(stage);
resize.observe(story);
addEventListener("scroll", schedule, { passive: true });
