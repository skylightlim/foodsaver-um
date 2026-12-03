// Shrinks a photo in the browser before it is sent, so a 4 MB phone photo becomes a
// ~200 KB JPEG. This is display work only: Java still checks the file is a real image
// and not too big (PhotoStore.java).

/**
 * File from <input type="file"> -> JPEG Blob, at most `maxSide` pixels on the long side.
 * Keeps the photo the right way up (phones store rotation separately).
 */
export async function shrinkPhoto(file, { maxSide = 1280, quality = 0.82 } = {}) {
  if (!file || !file.type.startsWith('image/')) {
    throw new Error('That file is not a photo. Please choose a JPEG, PNG or WebP image.');
  }
  let source;
  try {
    source = await createImageBitmap(file, { imageOrientation: 'from-image' });
  } catch {
    source = await loadImage(file); // older browsers
  }
  const w = source.width;
  const h = source.height;
  const scale = Math.min(1, maxSide / Math.max(w, h));
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(w * scale);
  canvas.height = Math.round(h * scale);
  const ctx = canvas.getContext('2d');
  ctx.fillStyle = '#fff'; // transparent PNGs get a white background, not black
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  ctx.drawImage(source, 0, 0, canvas.width, canvas.height);
  source.close?.();
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', quality));
  if (!blob) throw new Error('This browser could not read that photo. Try another one.');
  return blob;
}

function loadImage(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve(img);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('This browser could not read that photo. Try another one.'));
    };
    img.src = url;
  });
}
