const motion = matchMedia("(prefers-reduced-motion: reduce)");
const factory = document.querySelector(".factory");
const stage = document.querySelector(".stage");
const chapters = [...document.querySelectorAll(".chapter")];
const press = document.querySelector(".stage-press");
const ribbon = document.querySelector(".ribbon");
const phone = document.querySelector(".stage-phone");
const traveler = document.querySelector(".traveler");
const message = document.querySelector(".message");

const clamp = (value, min = 0, max = 1) => Math.max(min, Math.min(max, value));
function ease(value) {
  const t = clamp(value);
  return t * t * (3 - 2 * t);
}

const panels = Array.from({ length: 20 }, (_, index) => {
  const panel = document.createElement("span");
  panel.textContent = ["?", "", "?", ""][index % 4];
  ribbon.append(panel);
  return panel;
});

// Integrate the paper tangent so neighboring panels share an edge as the strip curls.
function windPaper(width, height, wrap) {
  const length = width * (.52 + 1.05 * wrap) / panels.length;
  let x = width * (.39 - .26 * wrap);
  let z = 0;
  ribbon.style.transform = `translateY(${height * (.12 - .2 * wrap)}px) rotateZ(${28 - 40 * wrap}deg) rotateX(${-12 * wrap}deg)`;
  panels.forEach((panel, index) => {
    const angle = (index / panels.length - .27) * Math.PI * 1.58 * wrap;
    panel.style.width = `${length + 1}px`;
    panel.style.transform = `translate3d(${x}px, 0, ${z}px) rotateY(${angle}rad)`;
    x += length * Math.cos(angle);
    z -= length * Math.sin(angle);
  });
}

let frame = 0;
let geometry;
function measure() {
  const target = message.querySelector("i");
  let chatX = target.offsetWidth / 2;
  let chatY = target.offsetHeight / 2;
  for (let node = target; node && node !== stage; node = node.offsetParent) {
    chatX += node.offsetLeft;
    chatY += node.offsetTop;
  }
  geometry = {
    chatX, chatY,
    stickerX: traveler.offsetLeft + traveler.offsetWidth / 2,
    stickerY: traveler.offsetTop + traveler.offsetHeight / 2,
    startX: press.offsetLeft + press.offsetWidth * .59,
    startY: press.offsetTop + press.offsetHeight * .755,
    screenX: phone.offsetLeft + phone.offsetWidth * .48,
    screenY: phone.offsetTop + phone.offsetHeight * .33,
    width: stage.clientWidth,
    height: stage.clientHeight,
    offsets: chapters.map(chapter => chapter.offsetTop - chapters[0].offsetTop),
    travel: factory.offsetHeight - stage.offsetHeight
  };
  delete factory.dataset.progress;
  schedule();
}

function render() {
  frame = 0;
  if (motion.matches) return;
  const { width, height, offsets, travel } = geometry;
  const scroll = Math.max(0, -factory.getBoundingClientRect().top);

  const dialAt = offsets[1];
  const sendAt = Math.min(travel, offsets[2]);
  const progress = clamp(scroll / Math.max(1, sendAt)).toFixed(4);
  if (factory.dataset.progress === progress) return;
  factory.dataset.progress = progress;
  const peel = ease(scroll / (dialAt * .52));
  const wrap = ease((scroll - dialAt * .32) / (dialAt * .68));
  const send = ease((scroll - dialAt) / Math.max(1, sendAt - dialAt));
  const intoPhone = ease(send / .44);
  const outToChat = ease((send - .42) / .58);


  press.style.transform = `translate3d(${width * (.065 * peel - .72 * wrap)}px, ${height * (.05 * peel + .12 * wrap)}px, 0) rotate(${-7 * peel - 14 * wrap}deg) scale(${1 + .12 * peel})`;
  press.style.opacity = 1 - ease((wrap - .62) / .38);
  ribbon.style.opacity = ease(wrap * 5) * (1 - send);
  if (wrap > 0 && send < 1) windPaper(width, height, wrap);
  phone.style.opacity = ease((wrap - .22) * 2.5);
  phone.style.transform = `translate3d(${width * (.77 * (1 - wrap) - .18 * send)}px, ${height * (.16 * (1 - wrap) + .05 * send)}px, 0) rotate(${15 - 9 * wrap - 13 * send}deg)`;
  message.style.opacity = ease(send * 2);
  message.style.transform = `translate3d(${width * .15 * (1 - send)}px, ${height * .13 * (1 - send)}px, 0) rotate(${8 * (1 - send)}deg)`;

  const mix = (a, b, t) => a + (b - a) * t;
  const { startX, startY, screenX, screenY, chatX, chatY, stickerX, stickerY } = geometry;
  const dock = ease((wrap - .25) / .75);
  const lift = mix(startY, height * .29, peel);
  const x = mix(mix(startX + width * .09 * peel, screenX - width * .18 * send, dock), chatX, outToChat);
  const y = mix(mix(lift, screenY + height * .05 * send, dock), chatY, outToChat);
  const arc = Math.sin(Math.PI * outToChat);
  const curl = Math.sin(Math.PI * peel);
  traveler.style.opacity = ease(peel * 6) * (1 - ease((dock - .65) / .35) + ease(outToChat * 5));
  traveler.style.transform = `translate3d(${x - stickerX}px, ${y - stickerY - height * .18 * arc}px, 0)
    rotateX(${-44 * curl}deg) rotateY(${32 * arc}deg)
    rotateZ(${-20 * peel + 18 * dock + 19 * arc}deg) scale(${1 + .22 * curl - .19 * intoPhone + .19 * outToChat})`;
}

function schedule() {
  if (!frame && !motion.matches) frame = requestAnimationFrame(render);
}
addEventListener("scroll", schedule, { passive: true });
const observer = new ResizeObserver(measure);
for (const element of [factory, stage, message, phone, press]) observer.observe(element);
document.fonts.ready.then(measure);
motion.addEventListener("change", () => {
  for (const layer of [press, ribbon, phone, traveler, message]) layer.removeAttribute("style");
  delete factory.dataset.progress;
  measure();
});
measure();

const dial = document.querySelector(".dial");
const pack = document.querySelector("#pack");
const selection = document.querySelector("output");
const packs = ["Basics", "Daily Junk", "Unhinged", "Messy Notes"];
function selectPack(index) {
  pack.value = clamp(index, 0, packs.length - 1);
  const current = pack.valueAsNumber;
  pack.setAttribute("aria-valuetext", packs[current]);
  selection.value = `0${current + 1} / ${packs[current]}`;
  dial.style.setProperty("--turn", `${67.5 - current * 45}deg`);
}
pack.addEventListener("input", () => selectPack(pack.valueAsNumber));

function pointerAngle(event) {
  const { left, bottom, width } = dial.getBoundingClientRect();
  return Math.atan2(event.clientX - left - width / 2, Math.max(1, bottom - event.clientY)) * 180 / Math.PI;
}
let gesture;
dial.addEventListener("pointerdown", event => {
  if (!event.isPrimary || event.button !== 0) return;
  gesture = { id: event.pointerId, angle: pointerAngle(event), index: pack.valueAsNumber, moved: false };
  dial.setPointerCapture(event.pointerId);
});
dial.addEventListener("pointermove", event => {
  if (gesture?.id !== event.pointerId) return;
  const delta = gesture.angle - pointerAngle(event);
  if (Math.abs(delta) < 6 && !gesture.moved) return;
  gesture.moved = true;
  selectPack(Math.round(gesture.index + delta / 45));
});
dial.addEventListener("pointerup", event => {
  if (gesture?.id === event.pointerId && !gesture.moved) {
    selectPack(Math.round(gesture.index + pointerAngle(event) / 45));
  }
  gesture = undefined;
});
dial.addEventListener("lostpointercapture", () => { gesture = undefined; });
selectPack(pack.valueAsNumber);
