import React, { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  Bolt,
  CheckCircle2,
  Copy,
  FolderOpen,
  Globe,
  HardDrive,
  Network,
  Rocket,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import {
  formatBytes,
  inspectRobloxApkInBrowser,
  sha256Hex,
  type ApkInspectionResult,
} from '../lib/apkInspector';
import { TEXTS } from '../lib/parityData';

interface LogLine {
  id: number;
  time: string;
  level: 'info' | 'success' | 'warn' | 'error';
  message: string;
}

interface InstallerWorkbenchProps {
  lang: 'en' | 'sv';
  onToggleLang: () => void;
}

function nowTime(): string {
  return new Date().toLocaleTimeString('en-GB', { hour12: false });
}

export const InstallerWorkbench: React.FC<InstallerWorkbenchProps> = ({ lang, onToggleLang }) => {
  const t = TEXTS[lang];
  const [host, setHost] = useState('192.168.1.155');
  const [ftpPort, setFtpPort] = useState('2121');

  const [apkFile, setApkFile] = useState<File | null>(null);
  const [pkgFile, setPkgFile] = useState<File | null>(null);
  const [bridgeFile, setBridgeFile] = useState<File | null>(null);
  const [settingsFile, setSettingsFile] = useState<File | null>(null);
  const [flagsFile, setFlagsFile] = useState<File | null>(null);

  const [pkgSha, setPkgSha] = useState<string | null>(null);
  const [bridgeSha, setBridgeSha] = useState<string | null>(null);
  const [inspection, setInspection] = useState<ApkInspectionResult | null>(null);
  const [busy, setBusy] = useState(false);

  const [logs, setLogs] = useState<LogLine[]>([
    {
      id: 1,
      time: nowTime(),
      level: 'info',
      message:
        'ROBDUX PS4 Installer ready. Default target: 192.168.1.155:2121 (BinLoader 9090, Debug 744).',
    },
    {
      id: 2,
      time: nowTime(),
      level: 'warn',
      message:
        'Browser mode: real APK inspection, SHA-256 hashing, and FastFlags fetch work here. LAN FTP (2121) & TCP (9090/744) require the native Android APK.',
    },
  ]);

  const nextLogId = useRef(3);
  const logEndRef = useRef<HTMLDivElement | null>(null);

  const apkInputRef = useRef<HTMLInputElement | null>(null);
  const pkgInputRef = useRef<HTMLInputElement | null>(null);
  const bridgeInputRef = useRef<HTMLInputElement | null>(null);
  const settingsInputRef = useRef<HTMLInputElement | null>(null);
  const flagsInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    logEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [logs.length]);

  const addLog = (level: LogLine['level'], message: string) => {
    const id = nextLogId.current++;
    setLogs((prev) => [...prev.slice(-299), { id, time: nowTime(), level, message }]);
  };

  const handleInspectApk = async () => {
    if (!apkFile) {
      addLog('error', 'ERROR: Please select an official Roblox x86-64 .apk file first.');
      return;
    }
    setBusy(true);
    setInspection(null);
    try {
      const result = await inspectRobloxApkInBrowser(apkFile, (status) => addLog('info', status));
      setInspection(result);
      addLog(
        'success',
        `Detected Roblox engine ${result.engineVersion} (libroblox.so ${result.engineBytes.toLocaleString()} bytes, ${result.assetCount} assets, token=${result.token})`
      );
      addLog('info', `Bundle root: ${result.bundleRoot}`);
      addLog('info', `assets.apk SHA-256: ${result.apkSha256}`);
      addLog('info', `libroblox.so SHA-256: ${result.engineSha256}`);
    } catch (err) {
      addLog('error', `ERROR: ${err instanceof Error ? err.message : String(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const handleSelectPkg = async (file: File | null) => {
    setPkgFile(file);
    setPkgSha(null);
    if (!file) return;
    addLog('info', `Selected Runtime PKG: ${file.name} (${formatBytes(file.size)})`);
    if (file.size <= 300 * 1024 * 1024) {
      try {
        const hex = await sha256Hex(await file.arrayBuffer());
        setPkgSha(hex);
        addLog('info', `Runtime PKG SHA-256: ${hex.slice(0, 16)}... -> target /data/pkg/000${file.name}`);
      } catch (err) {
        addLog('warn', `Could not hash PKG in browser memory: ${err instanceof Error ? err.message : String(err)}`);
      }
    }
  };

  const handleSelectBridge = async (file: File | null) => {
    setBridgeFile(file);
    setBridgeSha(null);
    if (!file) return;
    addLog('info', `Selected ABI Bridge BIN: ${file.name} (${formatBytes(file.size)})`);
    try {
      const hex = await sha256Hex(await file.arrayBuffer());
      setBridgeSha(hex);
      addLog('info', `Bridge payload SHA-256: ${hex.slice(0, 16)}... -> target ${host}:9090`);
    } catch (err) {
      addLog('warn', `Could not hash BIN: ${err instanceof Error ? err.message : String(err)}`);
    }
  };

  const handleTestFastFlags = async () => {
    setBusy(true);
    try {
      if (settingsFile) {
        const text = await settingsFile.text();
        const parsed = JSON.parse(text) as { applicationSettings?: unknown };
        if (parsed && typeof parsed.applicationSettings === 'object' && parsed.applicationSettings !== null) {
          addLog('success', `Using local client-settings.json (${text.length} bytes, valid applicationSettings dict)`);
        } else {
          throw new Error('Invalid client-settings.json: missing applicationSettings dict');
        }
        return;
      }

      addLog('info', 'Fetching live public AndroidApp FastFlags from Roblox CDN...');
      const resp = await fetch('/api/client-settings');
      const data = (await resp.json()) as {
        source: 'live' | 'fallback';
        bytes: number;
        flagCount: number;
        warning?: string;
      };
      if (data.source === 'live') {
        addLog(
          'success',
          `Fetched live client-settings.json (${data.bytes.toLocaleString()} bytes, ${data.flagCount.toLocaleString()} FastFlags)`
        );
      } else {
        addLog(
          'warn',
          `Warning: could not fetch live FastFlags (${data.warning ?? 'unknown'}); using minimal fallback {"applicationSettings":{}}.`
        );
      }
    } catch (err) {
      addLog('error', `ERROR: ${err instanceof Error ? err.message : String(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const reportNativeOnly = (operation: string, targetDetail: string) => {
    addLog(
      'error',
      `UNSUPPORTED IN BROWSER: "${operation}" (${targetDetail}) requires raw TCP/FTP sockets on your local Wi-Fi. No upload or probe was faked. Download the native Android Studio project ZIP to build and run on your phone.`
    );
  };

  const copyLogs = async () => {
    const text = logs.map((l) => `[${l.time}] ${l.message}`).join('\n');
    await navigator.clipboard.writeText(text);
    addLog('info', 'Copied log output to clipboard.');
  };

  return (
    <div className="space-y-5">
      {/* Compact Header matching Kotlin UI */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-[#66e0ff]">{t.title}</h2>
          <p className="text-sm text-[#9fb3c8]">{t.subtitle}</p>
        </div>
        <button
          type="button"
          onClick={onToggleLang}
          className="inline-flex w-fit items-center gap-2 rounded-lg border border-[#28354f] bg-[#1e2940] px-3 py-1.5 text-xs font-semibold text-white transition hover:border-[#66e0ff]/60"
        >
          <Globe className="h-3.5 w-3.5 text-[#66e0ff]" />
          {t.langBtn}
        </button>
      </div>

      {/* Main 2-column grid on wide screens */}
      <div className="grid gap-5 lg:grid-cols-12">
        <div className="space-y-4 lg:col-span-7">
          {/* Connection Target Card */}
          <div className="rounded-xl border border-[#28354f] bg-[#182032] p-4 space-y-3">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs font-medium text-[#9fb3c8]">{t.host}</label>
                <input
                  type="text"
                  value={host}
                  onChange={(e) => setHost(e.target.value)}
                  className="w-full rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-2 font-mono text-sm text-white outline-none focus:border-[#66e0ff]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#9fb3c8]">{t.ftpPort}</label>
                <input
                  type="text"
                  value={ftpPort}
                  onChange={(e) => setFtpPort(e.target.value.replace(/\D/g, '').slice(0, 5))}
                  className="w-full rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-2 font-mono text-sm text-white outline-none focus:border-[#66e0ff]"
                />
              </div>
            </div>

            <div className="grid grid-cols-3 gap-2">
              {[
                { label: `FTP ${ftpPort || '2121'}`, detail: 'Native only' },
                { label: 'BIN 9090', detail: 'Native only' },
                { label: 'DBG 744', detail: 'Native only' },
              ].map((p) => (
                <div
                  key={p.label}
                  className="flex items-center justify-center gap-2 rounded-lg border border-[#28354f] bg-[#0f1522] px-2 py-1.5"
                >
                  <span className="h-2 w-2 rounded-full bg-[#64748b]" />
                  <span className="font-mono text-xs text-[#cbd5e1]">{p.label}</span>
                </div>
              ))}
            </div>

            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                disabled={busy}
                onClick={() => reportNativeOnly('Check PS4 Ports', `${host}:${ftpPort}, 9090, 744`)}
                className="inline-flex flex-1 items-center justify-center gap-2 rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-2 text-xs font-semibold text-[#66e0ff] transition hover:border-[#66e0ff]/50 disabled:opacity-50"
              >
                <Network className="h-3.5 w-3.5" />
                {t.checkPorts}
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={handleTestFastFlags}
                className="inline-flex flex-1 items-center justify-center gap-2 rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-2 text-xs font-semibold text-[#e2e8f0] transition hover:border-[#66e0ff]/50 disabled:opacity-50"
              >
                <Globe className="h-3.5 w-3.5 text-[#3fb950]" />
                {t.testFlags}
              </button>
            </div>
          </div>

          {/* File Pickers Card */}
          <div className="rounded-xl border border-[#28354f] bg-[#182032] p-4 space-y-3">
            <FileRow
              label={t.apk}
              file={apkFile}
              placeholder="No .apk selected"
              browseLabel={t.browse}
              accept=".apk,application/vnd.android.package-archive"
              inputRef={apkInputRef}
              onPick={(f) => {
                setApkFile(f);
                setInspection(null);
                if (f) addLog('info', `Selected APK: ${f.name} (${formatBytes(f.size)})`);
              }}
            />
            <FileRow
              label={t.pkg}
              file={pkgFile}
              sublabel={pkgSha ? `sha256: ${pkgSha.slice(0, 16)}... -> /data/pkg/000${pkgFile?.name}` : undefined}
              placeholder="No .pkg selected"
              browseLabel={t.browse}
              accept=".pkg"
              inputRef={pkgInputRef}
              onPick={(f) => void handleSelectPkg(f)}
            />
            <FileRow
              label={t.bridge}
              file={bridgeFile}
              sublabel={bridgeSha ? `sha256: ${bridgeSha.slice(0, 16)}... -> ${host}:9090` : undefined}
              placeholder="No .bin selected"
              browseLabel={t.browse}
              accept=".bin"
              inputRef={bridgeInputRef}
              onPick={(f) => void handleSelectBridge(f)}
            />

            <div className="grid grid-cols-1 gap-3 border-t border-[#28354f]/70 pt-3 sm:grid-cols-2">
              <FileRow
                label={t.settings}
                file={settingsFile}
                placeholder="Optional override"
                browseLabel={t.browse}
                accept=".json,application/json"
                inputRef={settingsInputRef}
                onPick={(f) => {
                  setSettingsFile(f);
                  if (f) addLog('info', `Selected client-settings.json: ${f.name}`);
                }}
              />
              <FileRow
                label={t.flags}
                file={flagsFile}
                placeholder="Optional override"
                browseLabel={t.browse}
                accept=".txt,text/plain"
                inputRef={flagsInputRef}
                onPick={(f) => {
                  setFlagsFile(f);
                  if (f) addLog('info', `Selected native-flag-names.txt: ${f.name}`);
                }}
              />
            </div>

            {apkFile && (
              <button
                type="button"
                disabled={busy}
                onClick={handleInspectApk}
                className="inline-flex w-full items-center justify-center gap-2 rounded-lg border border-[#66e0ff]/40 bg-[#0f1522] px-3 py-2 text-xs font-semibold text-[#66e0ff] transition hover:bg-[#66e0ff]/10 disabled:opacity-50"
              >
                <Search className="h-3.5 w-3.5" />
                {busy ? 'Inspecting APK...' : `${t.inspectApk} (Real Browser Verification)`}
              </button>
            )}

            {inspection && (
              <div className="rounded-lg border border-[#3fb950]/40 bg-[#0f1522] p-3 text-xs space-y-1">
                <div className="flex items-center gap-2 font-semibold text-[#3fb950]">
                  <CheckCircle2 className="h-4 w-4" />
                  Engine {inspection.engineVersion} • {inspection.assetCount} assets
                </div>
                <div className="font-mono text-[#66e0ff]">token: {inspection.token}</div>
                <div className="font-mono text-[#9fb3c8]">bundle: {inspection.bundleRoot}</div>
                <div className="font-mono text-[#9fb3c8]">
                  libroblox.so: {inspection.engineBytes.toLocaleString()} bytes • sha256 {inspection.engineSha256.slice(0, 24)}...
                </div>
                <div className="font-mono text-[#9fb3c8]">
                  assets.apk: {inspection.apkBytes.toLocaleString()} bytes • sha256 {inspection.apkSha256.slice(0, 24)}...
                </div>
              </div>
            )}
          </div>

          {/* 4 Operation Buttons matching Python GUI */}
          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
            <button
              type="button"
              onClick={() => reportNativeOnly(t.btnProvision, `${host}:${ftpPort}`)}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#1f6feb] px-3 py-2.5 text-xs font-semibold text-white transition hover:bg-[#317df0]"
            >
              <FolderOpen className="h-4 w-4 shrink-0" />
              <span className="truncate">{t.btnProvision}</span>
            </button>
            <button
              type="button"
              onClick={() => reportNativeOnly(t.btnPkg, `/data/pkg/000${pkgFile?.name ?? '<pkg>'}`)}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#238636] px-3 py-2.5 text-xs font-semibold text-white transition hover:bg-[#2ea043]"
            >
              <HardDrive className="h-4 w-4 shrink-0" />
              <span className="truncate">{t.btnPkg}</span>
            </button>
            <button
              type="button"
              onClick={() => reportNativeOnly(t.btnBridge, `${host}:9090 -> check 744`)}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#8957e5] px-3 py-2.5 text-xs font-semibold text-white transition hover:bg-[#9b6ef0]"
            >
              <Bolt className="h-4 w-4 shrink-0" />
              <span className="truncate">{t.btnBridge}</span>
            </button>
            <button
              type="button"
              onClick={() => reportNativeOnly(t.btnAll, `${host}:${ftpPort}, 9090, 744`)}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#d29922] px-3 py-2.5 text-xs font-semibold text-[#111622] transition hover:bg-[#e3a82b]"
            >
              <Rocket className="h-4 w-4 shrink-0" />
              <span className="truncate">{t.btnAll}</span>
            </button>
          </div>
        </div>

        {/* Live Verification Log Panel */}
        <div className="flex flex-col rounded-xl border border-[#28354f] bg-[#182032] p-4 lg:col-span-5">
          <div className="mb-2 flex items-center justify-between">
            <span className="text-xs font-semibold text-[#9fb3c8]">{t.logLabel}</span>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => void copyLogs()}
                className="inline-flex items-center gap-1 rounded border border-[#28354f] bg-[#0f1522] px-2 py-1 text-[11px] text-[#9fb3c8] hover:text-white"
              >
                <Copy className="h-3 w-3" />
                Copy
              </button>
              <button
                type="button"
                onClick={() => setLogs([])}
                className="inline-flex items-center gap-1 rounded border border-[#28354f] bg-[#0f1522] px-2 py-1 text-[11px] text-[#9fb3c8] hover:text-white"
              >
                <Trash2 className="h-3 w-3" />
                Clear
              </button>
            </div>
          </div>

          <div className="h-[420px] overflow-y-auto rounded-lg border border-[#28354f]/70 bg-[#0b0f19] p-3 font-mono text-[11px] leading-relaxed">
            {logs.length === 0 ? (
              <div className="text-[#64748b]">Log cleared. Select an APK or test FastFlags to see live output.</div>
            ) : (
              logs.map((line) => (
                <div
                  key={line.id}
                  className={
                    line.level === 'success'
                      ? 'text-[#3fb950]'
                      : line.level === 'warn'
                        ? 'text-[#e3b341]'
                        : line.level === 'error'
                          ? 'text-[#f85149]'
                          : 'text-[#d6e4f0]'
                  }
                >
                  <span className="mr-2 text-[#64748b]">[{line.time}]</span>
                  <span className="break-words">{line.message}</span>
                </div>
              ))
            )}
            <div ref={logEndRef} />
          </div>

          <div className="mt-3 flex items-start gap-2 rounded-lg border border-[#e3b341]/30 bg-[#e3b341]/10 p-2.5 text-[11px] text-[#e3b341]">
            <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
            <span>
              Real PS4 FTP (2121), BinLoader (9090), and Debug (744) sockets are never faked here. Use the{' '}
              <strong className="font-semibold text-white">Download Android Project ZIP</strong> button to compile the
              native Kotlin APK.
            </span>
          </div>
        </div>
      </div>
    </div>
  );
};

interface FileRowProps {
  label: string;
  file: File | null;
  sublabel?: string;
  placeholder: string;
  browseLabel: string;
  accept: string;
  inputRef: React.RefObject<HTMLInputElement | null>;
  onPick: (file: File | null) => void;
}

const FileRow: React.FC<FileRowProps> = ({
  label,
  file,
  sublabel,
  placeholder,
  browseLabel,
  accept,
  inputRef,
  onPick,
}) => (
  <div>
    <label className="mb-1 block text-xs font-medium text-[#e2e8f0]">{label}</label>
    <div className="flex items-center gap-2">
      <div className="flex min-w-0 flex-1 items-center justify-between gap-2 rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-2">
        <div className="min-w-0 flex-1">
          <div
            className={`truncate text-xs ${
              file ? 'font-mono text-white' : 'text-[#64748b]'
            }`}
          >
            {file ? `${file.name} (${formatBytes(file.size)})` : placeholder}
          </div>
          {sublabel && <div className="truncate font-mono text-[10px] text-[#9fb3c8]">{sublabel}</div>}
        </div>
        {file && (
          <button
            type="button"
            onClick={() => {
              if (inputRef.current) inputRef.current.value = '';
              onPick(null);
            }}
            className="text-[#64748b] hover:text-white"
            aria-label="Clear file"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        )}
      </div>
      <input
        ref={inputRef}
        type="file"
        accept={accept}
        className="hidden"
        onChange={(e) => onPick(e.target.files?.[0] ?? null)}
      />
      <button
        type="button"
        onClick={() => inputRef.current?.click()}
        className="shrink-0 rounded-lg border border-[#28354f] bg-[#1e2940] px-3 py-2 text-xs font-medium text-white transition hover:border-[#66e0ff]/60"
      >
        {browseLabel}
      </button>
    </div>
  </div>
);
