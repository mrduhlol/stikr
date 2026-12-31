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

let frame = 0;
let geometry;
function measure() {
  geometry = {
    width: stage.clientWidth,
    height: stage.clientHeight,
    offsets: chapters.map(chapter => chapter.offsetTop - chapters[0].offsetTop),
    travel: factory.offsetHeight - stage.offsetHeight
  };
  schedule();
}

function render() {
  frame = 0;
  if (motion.matches) return;
  const { width, height, offsets, travel } = geometry;
  const scroll = Math.max(0, -factory.getBoundingClientRect().top);
  if (scroll === 0 && factory.dataset.progress === "0.000") return;
  const dialAt = offsets[1];
  const sendAt = Math.min(travel, offsets[2]);
  const peel = ease(scroll / (dialAt * .52));
  const wrap = ease((scroll - dialAt * .32) / (dialAt * .68));
  const send = ease((scroll - dialAt) / Math.max(1, sendAt - dialAt));
  const intoPhone = ease(send / .44);
  const outToChat = ease((send - .42) / .58);
  factory.dataset.progress = clamp(scroll / Math.max(1, sendAt)).toFixed(3);

  press.style.transform = `translate3d(${width * (.065 * peel - .72 * wrap)}px, ${height * (.05 * peel + .12 * wrap)}px, 0) rotate(${-7 * peel - 14 * wrap}deg) scale(${1 + .12 * peel})`;
  press.style.opacity = 1 - ease((wrap - .62) / .38);
  ribbon.style.opacity = ease(wrap * 5) * (1 - send);
  ribbon.style.borderRadius = `${wrap * 50}%`;
  ribbon.style.transform = `translate3d(${width * (.10 - .14 * wrap)}px, ${height * (.07 - .25 * wrap)}px, 0) rotate(${29 - 42 * wrap}deg) rotateX(${52 * wrap}deg) scaleY(${1 + 3.1 * wrap})`;
  phone.style.opacity = ease(wrap * 3);
  phone.style.transform = `translate3d(${width * (.46 * (1 - wrap) - .18 * send)}px, ${height * (.16 * (1 - wrap) + .05 * send)}px, 0) rotate(${15 - 9 * wrap - 13 * send}deg)`;
  message.style.opacity = ease(send * 2);
  message.style.transform = `translate3d(${width * .15 * (1 - send)}px, ${height * .13 * (1 - send)}px, 0) rotate(${8 - 10 * send}deg)`;

  const x = .035 * peel + .12 * wrap - .305 * intoPhone + .415 * outToChat;
  const y = -.28 * peel - .10 * wrap + .075 * intoPhone + .025 * outToChat - .14 * Math.sin(Math.PI * outToChat);
  traveler.style.transform = `translate3d(${width * x}px, ${height * y}px, 0) rotate(${-23 * peel + 17 * wrap - 16 * intoPhone + 20 * outToChat}deg) scale(${.87 + .27 * peel - .39 * intoPhone + .23 * outToChat})`;
}

function schedule() {
  if (!frame && !motion.matches) frame = requestAnimationFrame(render);
}
addEventListener("scroll", schedule, { passive: true });
new ResizeObserver(measure).observe(factory);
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
