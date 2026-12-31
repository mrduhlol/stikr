const story = document.querySelector("#factory");
const stage = story.querySelector(".stage");
const canvas = stage.querySelector("canvas");
const reduced = matchMedia("(prefers-reduced-motion: reduce)");
const film = stage.querySelector("video");
let targetProgress = 0;

function seekVideo() {
  if (!visible || reduced.matches || film.seeking || film.error || film.readyState < 1) return;
  // The last of 73 frames at 12 fps begins at 6 seconds.
  const time = targetProgress * 6;
  if (Math.abs(film.currentTime - time) > 0.00001) {
    film.currentTime = time;
  } else if (film.readyState >= 2) {
    film.hidden = false;
  }
}

function drawVideo(progress) {
  targetProgress = progress;
  if (!film.hasAttribute("src")) {
    film.poster = film.dataset.poster;
    film.preload = "auto";
    film.src = film.dataset.src;
    film.load();
  }
  seekVideo();
}

film.addEventListener("loadedmetadata", seekVideo);
film.addEventListener("loadeddata", seekVideo);
film.addEventListener("canplay", seekVideo);
film.addEventListener("seeked", seekVideo);
film.addEventListener("error", () => { film.hidden = true; });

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
  schedule();
}

async function load() {
  loading = true;
  try {
    if (!window.WebGL2RenderingContext) {
      fallback();
      return;
    }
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
  if (!visible || reduced.matches) return;
  if (!scene && !failed) {
    if (!loading) load();
    return;
  }
  const bounds = story.getBoundingClientRect();
  // Reserve the last few scroll pixels for a stable landing on short pages.
  const available = document.documentElement.scrollHeight - innerHeight - (scrollY + bounds.top);
  const distance = Math.max(1, Math.min(available, bounds.height - stage.offsetHeight) - 1);
  const progress = Math.min(1, Math.max(0, bounds.top > -0.5 ? 0 : -bounds.top / distance));
  if (failed) {
    drawVideo(progress);
    return;
  }
  try {
    scene.draw(progress, stage.clientWidth, stage.clientHeight);
    canvas.hidden = false;
  } catch {
    fallback();
  }
}

function schedule() {
  if (visible && !frame && !reduced.matches) frame = requestAnimationFrame(draw);
}

reduced.addEventListener("change", () => {
  if (reduced.matches) {
    canvas.hidden = true;
    film.hidden = true;
    if (film.hasAttribute("src")) {
      film.removeAttribute("src");
      film.load();
    }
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
