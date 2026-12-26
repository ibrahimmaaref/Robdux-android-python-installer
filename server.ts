import express from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import JSZip from 'jszip';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const ANDROID_PROJECT_DIR = path.resolve(__dirname, 'android-project');
const SETTINGS_URL = 'https://clientsettingscdn.roblox.com/v2/settings/application/AndroidApp';
const SETTINGS_FALLBACK = '{"applicationSettings":{}}\n';

interface ProjectFile {
  path: string;
  size: number;
  content: string;
}

function collectFiles(baseDir: string, currentDir: string, out: ProjectFile[]): void {
  const entries = fs.readdirSync(currentDir, { withFileTypes: true });
  entries.sort((a, b) => {
    if (a.isDirectory() && !b.isDirectory()) return -1;
    if (!a.isDirectory() && b.isDirectory()) return 1;
    return a.name.localeCompare(b.name);
  });

  for (const entry of entries) {
    const fullPath = path.join(currentDir, entry.name);
    if (entry.isDirectory()) {
      collectFiles(baseDir, fullPath, out);
    } else if (entry.isFile()) {
      const relPath = path.relative(baseDir, fullPath).split(path.sep).join('/');
      const content = fs.readFileSync(fullPath, 'utf8');
      const stat = fs.statSync(fullPath);
      out.push({ path: relPath, size: stat.size, content });
    }
  }
}

async function createServer(): Promise<void> {
  const app = express();
  const isProd = process.env.NODE_ENV === 'production';

  app.get('/api/android-files', (_req, res) => {
    try {
      if (!fs.existsSync(ANDROID_PROJECT_DIR)) {
        res.status(404).json({ error: 'Android project directory not found' });
        return;
      }
      const files: ProjectFile[] = [];
      collectFiles(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR, files);
      res.json({
        projectName: 'ROBDUX-PS4-Installer',
        fileCount: files.length,
        files,
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err);
      res.status(500).json({ error: message });
    }
  });

  app.get('/api/download-android-zip', async (_req, res) => {
    try {
      if (!fs.existsSync(ANDROID_PROJECT_DIR)) {
        res.status(404).json({ error: 'Android project directory not found' });
        return;
      }
      const files: ProjectFile[] = [];
      collectFiles(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR, files);

      const zip = new JSZip();
      const rootFolder = zip.folder('ROBDUX-PS4-Installer');
      for (const file of files) {
        rootFolder?.file(file.path, file.content);
      }

      const buffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="ROBDUX-PS4-Installer-Android.zip"');
      res.setHeader('Content-Length', String(buffer.length));
      res.send(buffer);
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err);
      res.status(500).json({ error: message });
    }
  });

  app.get('/api/client-settings', async (_req, res) => {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 15_000);
    try {
      const response = await fetch(SETTINGS_URL, {
        headers: {
          'User-Agent': 'RobduxPS4-Installer/1.0',
          Accept: 'application/json',
        },
        signal: controller.signal,
      });
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const text = await response.text();
      const parsed = JSON.parse(text) as { applicationSettings?: unknown };
      if (parsed && typeof parsed.applicationSettings === 'object' && parsed.applicationSettings !== null) {
        const keyCount = Object.keys(parsed.applicationSettings as Record<string, unknown>).length;
        res.json({
          source: 'live',
          endpoint: SETTINGS_URL,
          bytes: Buffer.byteLength(text, 'utf8'),
          flagCount: keyCount,
          preview: text.slice(0, 1200),
        });
        return;
      }
      throw new Error('Response missing applicationSettings object');
    } catch (err) {
      const reason = err instanceof Error ? err.message : String(err);
      res.json({
        source: 'fallback',
        endpoint: SETTINGS_URL,
        bytes: Buffer.byteLength(SETTINGS_FALLBACK, 'utf8'),
        flagCount: 0,
        warning: reason,
        preview: SETTINGS_FALLBACK,
      });
    } finally {
      clearTimeout(timer);
    }
  });

  if (!isProd) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  const port = Number(process.env.PORT || 3000);
  app.listen(port, '0.0.0.0', () => {
    console.log(`ROBDUX PS4 Installer server listening on http://localhost:${port}`);
  });
}

createServer().catch((err) => {
  console.error(err);
  process.exit(1);
});
