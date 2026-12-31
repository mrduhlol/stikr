import {
  AnimationMixer, DirectionalLight, HemisphereLight, LoopOnce, PCFSoftShadowMap, ShadowMaterial, WebGLRenderer
} from "three";
import { GLTFLoader } from "three/addons/loaders/GLTFLoader.js";

export function createTimeline(scene, clips) {
  const mixer = new AnimationMixer(scene);
  const duration = Math.max(...clips.map(clip => clip.duration));
  if (!Number.isFinite(duration) || duration <= 0) throw new Error("Missing animation");
  const actions = clips.map(clip => {
    const action = mixer.clipAction(clip);
    action.setLoop(LoopOnce, 1);
    action.clampWhenFinished = true;
    return action.play();
  });
  return progress => {
    // A clamped action pauses at its last key. Restore every action before a reverse seek.
    for (const action of actions) action.reset();
    mixer.setTime(Math.max(0, Math.min(1, progress)) * duration);
  };
}

export async function loadFactory(canvas, url, onFailure) {
  const context = canvas.getContext("webgl2", {
    alpha: true, antialias: true, powerPreference: "low-power"
  });
  if (!context) throw new Error("WebGL 2 unavailable");
  const renderer = new WebGLRenderer({ canvas, context, alpha: true });
  let scene;
  let disposed = false;
  function dispose() {
    if (disposed) return;
    disposed = true;
    canvas.removeEventListener("webglcontextlost", onFailure);
    scene?.traverse(object => {
      object.shadow?.dispose();
      object.geometry?.dispose();
      const materials = Array.isArray(object.material) ? object.material : [object.material];
      for (const material of materials) {
        material?.map?.dispose();
        material?.dispose();
      }
    });
    renderer.dispose();
  }
  try {
    const asset = await new GLTFLoader().loadAsync(url);
    scene = asset.scene;
    const camera = asset.cameras.find(item => /factory.*scroll.*camera/i.test(item.name)) ?? asset.cameras[0];
    if (!camera || context.isContextLost()) throw new Error("Scene unavailable");
    const seek = createTimeline(scene, asset.animations);
    if (!scene.getObjectByProperty("isLight", true)) {
      const key = new DirectionalLight(0xfff4e4, 2.5);
      key.position.set(-4, 8, 5);
      key.castShadow = true;
      key.shadow.mapSize.setScalar(canvas.parentElement.clientWidth < 650 ? 512 : 1024);
      Object.assign(key.shadow.camera, { left: -6, right: 6, top: 7, bottom: -5, near: 0.1, far: 26 });
      key.shadow.camera.updateProjectionMatrix();
      key.shadow.normalBias = 0.015;
      renderer.shadowMap.enabled = true;
      renderer.shadowMap.type = PCFSoftShadowMap;
      scene.traverse(object => {
        if (!object.isMesh) return;
        if (object.name === "Studio_floor") {
          object.material = new ShadowMaterial({ opacity: 0.22, color: 0x482f19 });
          object.receiveShadow = true;
        } else {
          object.castShadow = true;
          if (object.material.metalness > 0.5) object.material.metalness *= 0.7;
        }
      });
      scene.add(new HemisphereLight(0xfffaf0, 0xe2d9c6, 2.15), key);
    }
    const aspect = camera.aspect;
    const fov = camera.fov;
    let lastWidth, lastHeight, lastProgress;
    canvas.addEventListener("webglcontextlost", onFailure);
    return {
      dispose,
      draw(progress, width, height) {
        if (disposed || !width || !height) return;
        if (width !== lastWidth || height !== lastHeight) {
          const cap = width < 650 || navigator.deviceMemory <= 4 ? 1.2 : 1.6;
          renderer.setPixelRatio(Math.min(devicePixelRatio, cap, Math.sqrt(1600000 / (width * height))));
          renderer.setSize(width, height, false);
          camera.aspect = width / height;
          const fit = 1.06 * Math.max(1, aspect / camera.aspect);
          camera.fov = Math.atan(Math.tan(fov * Math.PI / 360) * fit) * 360 / Math.PI;
          camera.updateProjectionMatrix();
          lastWidth = width;
          lastHeight = height;
        } else if (progress === lastProgress) {
          return;
        }
        seek(progress);
        renderer.render(scene, camera);
        lastProgress = progress;
      }
    };
  } catch (error) {
    dispose();
    throw error;
  }
}
