import JSZip from 'jszip';

export interface ApkInspectionResult {
  engineVersion: string;
  engineSha256: string;
  engineBytes: number;
  apkSha256: string;
  apkBytes: number;
  assetCount: number;
  token: string;
  bundleRoot: string;
  identityDiagnostic: string;
}

const ENGINE_VERSION_RE = /\x00(2\.\d{3,4}\.0\.\d{3,5})\x00/g;

export async function sha256Hex(buffer: ArrayBuffer | Uint8Array): Promise<string> {
  const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  const digest = await crypto.subtle.digest('SHA-256', copy.buffer);
  const out = new Uint8Array(digest);
  let hex = '';
  for (let i = 0; i < out.length; i++) {
    hex += out[i].toString(16).padStart(2, '0');
  }
  return hex;
}

function bytesToLatin1String(bytes: Uint8Array, start: number, end: number): string {
  const CHUNK = 32768;
  let result = '';
  for (let i = start; i < end; i += CHUNK) {
    const slice = bytes.subarray(i, Math.min(i + CHUNK, end));
    result += String.fromCharCode(...slice);
  }
  return result;
}

export function detectMostFrequentEngineVersion(libBytes: Uint8Array): string {
  const WINDOW = 1024 * 1024; // 1 MiB window
  const OVERLAP = 64;
  const counts = new Map<string, number>();

  for (let offset = 0; offset < libBytes.length; offset += WINDOW - OVERLAP) {
    const end = Math.min(offset + WINDOW, libBytes.length);
    const acceptLimit = end < libBytes.length ? end - offset - OVERLAP : end - offset;
    const text = bytesToLatin1String(libBytes, offset, end);
    ENGINE_VERSION_RE.lastIndex = 0;
    let match: RegExpExecArray | null;
    while ((match = ENGINE_VERSION_RE.exec(text)) !== null) {
      if (match.index < acceptLimit) {
        const version = match[1];
        counts.set(version, (counts.get(version) ?? 0) + 1);
      }
    }
    if (end >= libBytes.length) break;
  }

  let bestVersion = '';
  let bestCount = 0;
  for (const [version, count] of counts.entries()) {
    if (count > bestCount) {
      bestVersion = version;
      bestCount = count;
    }
  }

  if (!bestVersion) {
    throw new Error('Could not detect embedded Roblox engine version in libroblox.so');
  }
  return bestVersion;
}

export async function inspectRobloxApkInBrowser(
  file: File,
  onStatus: (msg: string) => void
): Promise<ApkInspectionResult> {
  onStatus(`Reading ${file.name} (${formatBytes(file.size)})...`);
  const apkArrayBuffer = await file.arrayBuffer();
  const apkSha256 = await sha256Hex(apkArrayBuffer);

  onStatus('Parsing ZIP directory structure...');
  const zip = await JSZip.loadAsync(apkArrayBuffer);
  const libEntry = zip.file('lib/x86_64/libroblox.so');
  if (!libEntry) {
    throw new Error('APK does not contain lib/x86_64/libroblox.so (x86-64 Roblox APK required)');
  }
  const cacertEntry = zip.file('assets/ssl/cacert.pem');
  if (!cacertEntry) {
    throw new Error('APK is missing assets/ssl/cacert.pem');
  }

  let assetCount = 0;
  let hasContent = false;
  zip.forEach((relativePath, entry) => {
    if (!entry.dir && relativePath.startsWith('assets/')) {
      assetCount++;
      if (relativePath.startsWith('assets/content/')) {
        hasContent = true;
      }
    }
  });

  if (!hasContent) {
    throw new Error('APK is missing assets/content/');
  }

  onStatus('Extracting & hashing lib/x86_64/libroblox.so...');
  const libBytes = await libEntry.async('uint8array');
  const engineSha256 = await sha256Hex(libBytes);
  const engineVersion = detectMostFrequentEngineVersion(libBytes);
  const token = `roblox-${engineVersion.replaceAll('.', '_')}`;

  return {
    engineVersion,
    engineSha256,
    engineBytes: libBytes.byteLength,
    apkSha256,
    apkBytes: file.size,
    assetCount,
    token,
    bundleRoot: `/data/robdux/clients/${token}`,
    identityDiagnostic: `${engineVersion} 8192 android\n`,
  };
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(2)} MB`;
  const gb = mb / 1024;
  return `${gb.toFixed(2)} GB`;
}
