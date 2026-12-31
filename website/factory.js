const story = document.querySelector(".story");
const pin = document.querySelector(".pin");
const art = document.querySelector(".hero-art");
const press = art.querySelector(".hero-press");
const phone = art.querySelector(".hero-phone");
const accent = art.querySelector(".hero-sticker");
const patch = art.querySelector(".patch");
const context = patch.getContext("2d");
const reduced = matchMedia("(prefers-reduced-motion: reduce)");
const directory = "assets/motion/";
let assets;
let loading;
let geometry;
let previous;
let pending = false;

async function decode(file) {
  const image = new Image();
  image.alt = "";
  image.decoding = "async";
  image.src = directory + file;
  await image.decode();
  return image;
}

async function preload() {
  const response = await fetch(directory + "manifest.json");
  if (!response.ok) throw new Error("Motion manifest unavailable");
  const manifest = await response.json();
  const { frames, peel, phone: screen } = manifest;
  const files = new Set(frames.map(frame => frame.file));
  const images = new Map();
  const [actor, empty, final] = await Promise.all([
    decode(peel.asset), decode(screen.emptyAsset), decode(screen.finalAsset),
    ...Array.from(files, async file => images.set(file, await decode(file)))
  ]);
  actor.className = "actor";
  empty.className = final.className = "screen";
  empty.hidden = final.hidden = actor.hidden = true;
  art.append(empty, final, actor);
  patch.width = manifest.patchRect[2];
  patch.height = manifest.patchRect[3];
  assets = { manifest, images, actor, empty, final };
}

function place(element, left, top, width, height) {
  Object.assign(element.style, {
    left: left + "px", top: top + "px", width: width + "px", height: height + "px"
  });
}

function measure() {
  if (!assets || reduced.matches) return;
  const { manifest, actor, empty, final } = assets;
  const origin = art.getBoundingClientRect();
  const base = press.getBoundingClientRect();
  const left = base.left - origin.left;
  const top = base.top - origin.top;
  const [x, y, w, h] = manifest.patchRectNormalized;
  place(patch, left + x * base.width, top + y * base.height, w * base.width, h * base.height);

  // The phone rotates around its center. Transform the local point before adding
  // the center of the rotated image, which is invariant under that rotation.
  const rect = phone.getBoundingClientRect();
  const transform = getComputedStyle(phone).transform;
  const matrix = new DOMMatrix(transform);
  const width = parseFloat(getComputedStyle(phone).width);
  const height = parseFloat(getComputedStyle(phone).height);
  const centerX = rect.left - origin.left + rect.width / 2;
  const centerY = rect.top - origin.top + rect.height / 2;
  for (const layer of [empty, final]) {
    place(layer, centerX - width / 2, centerY - height / 2, width, height);
    layer.style.transform = transform;
  }
  const [u, v] = manifest.phone.stickerDestinationNormalized;
  const destination = matrix.transformPoint(new DOMPoint((u - .5) * width, (v - .5) * height));
  const [ax, ay] = manifest.peel.anchorNormalized;
  const [x0, , x1] = manifest.peel.bboxPx;
  const stickerWidth = base.width * (x1 - x0) / manifest.sourceSize[0];
  actor.style.width = stickerWidth + "px";
  geometry = {
    fromX: left + ax * base.width, fromY: top + ay * base.height,
    toX: centerX + destination.x, toY: centerY + destination.y,
    scale: width * manifest.phone.stickerWidthNormalized / stickerWidth,
    lift: base.height * .32,
    angle: Math.atan2(matrix.b, matrix.a) * 180 / Math.PI
  };
  pin.style.top = Math.min(0, innerHeight - pin.offsetHeight) + "px";
  schedule();
}

function ease(progress, start, end) {
  const t = Math.min(1, Math.max(0, (progress - start) / (end - start)));
  return t * t * (3 - 2 * t);
}

function draw() {
  pending = false;
  if (!geometry || reduced.matches) return;
  const { manifest, images, actor, empty, final } = assets;
  const { frames, peel, phone: screen } = manifest;
  const distance = Math.max(1, story.offsetHeight - pin.offsetHeight);
  const progress = Math.min(1, Math.max(0, -story.getBoundingClientRect().top / distance));
  const frame = frames.reduce((best, item) =>
    Math.abs(item.progress - progress) < Math.abs(best.progress - progress) ? item : best);
  if (frame.file !== previous) {
    context.clearRect(0, 0, patch.width, patch.height);
    if (frame.index) context.drawImage(images.get(frame.file), 0, 0);
    previous = frame.file;
  }

  accent.style.opacity = 1 - ease(progress, 0, .14);
  // Quantize the handoff to the nearest reachable CSS scroll pixel.
  const landed = progress * distance >= Math.round(screen.landAt * distance);
  empty.hidden = landed || progress <= screen.chatRevealStart;
  empty.style.opacity = ease(progress, screen.chatRevealStart, screen.chatRevealEnd);
  final.hidden = !landed;
  actor.hidden = landed || progress <= peel.begin;
  if (actor.hidden) return;

  const { fromX, fromY, toX, toY, lift, scale, angle } = geometry;
  const curl = ease(progress, peel.begin, peel.removed);
  const flight = ease(progress, peel.removed, screen.landAt);
  const arc = Math.sin(Math.PI * flight);
  const x = fromX + (toX - fromX) * flight;
  const y = fromY + (toY - fromY) * flight - lift * (arc + .11 * curl * (1 - flight));
  const size = 1 + (scale - 1) * flight + .48 * arc;
  actor.style.opacity = Math.max(frame.peelRemoval, curl);
  actor.style.transform = `translate3d(${x}px, ${y}px, 0) translate(-50%, -50%)
    perspective(650px) rotateX(${-28 * Math.sin(Math.PI * curl)}deg)
    rotate(${angle * flight - 18 * arc}deg) scale(${size})`;
  actor.style.filter = `drop-shadow(0 ${2 + arc * 15}px ${1 + arc * 8}px #49301955)`;
}

function schedule() {
  if (!pending && geometry && !reduced.matches) {
    pending = true;
    requestAnimationFrame(draw);
  }
}

async function configure() {
  if (reduced.matches) {
    story.classList.remove("active");
    accent.style.removeProperty("opacity");
    return;
  }
  try {
    loading ??= preload();
    await loading;
    if (reduced.matches) return;
    story.classList.add("active");
    measure();
  } catch {
    // The unmodified hero and direct APK links work without motion assets.
    story.classList.remove("active");
  }
}

const observer = new ResizeObserver(measure);
for (const element of [pin, art, press, phone]) observer.observe(element);
addEventListener("resize", measure);
addEventListener("scroll", schedule, { passive: true });
reduced.addEventListener("change", configure);
configure();
