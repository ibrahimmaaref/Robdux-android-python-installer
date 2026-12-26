import React, { useEffect, useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Search } from 'lucide-react';

interface AndroidFile {
  path: string;
  size: number;
  content: string;
}

export const SourceExplorer: React.FC = () => {
  const [files, setFiles] = useState<AndroidFile[]>([]);
  const [selectedPath, setSelectedPath] = useState<string>('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let active = true;
    fetch('/api/android-files')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json() as Promise<{ files: AndroidFile[] }>;
      })
      .then((data) => {
        if (!active) return;
        setFiles(data.files);
        const preferred =
          data.files.find((f) => f.path.endsWith('Ps4InstallerEngine.kt'))?.path ??
          data.files[0]?.path ??
          '';
        setSelectedPath(preferred);
      })
      .catch((err) => {
        if (!active) return;
        setError(err instanceof Error ? err.message : String(err));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const filteredFiles = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return files;
    return files.filter((f) => f.path.toLowerCase().includes(q));
  }, [files, query]);

  const activeFile = files.find((f) => f.path === selectedPath);

  const handleCopy = async () => {
    if (!activeFile) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  if (loading) {
    return (
      <div className="rounded-xl border border-[#28354f] bg-[#182032] p-8 text-center text-sm text-[#9fb3c8]">
        Loading native Android project files...
      </div>
    );
  }

  if (error) {
    return (
      <div className="rounded-xl border border-[#f85149]/40 bg-[#182032] p-6 text-sm text-[#f85149]">
        Failed to load Android project files: {error}
      </div>
    );
  }

  return (
    <div className="grid gap-4 lg:grid-cols-12">
      {/* File List */}
      <div className="flex flex-col rounded-xl border border-[#28354f] bg-[#182032] lg:col-span-4">
        <div className="border-b border-[#28354f] p-3">
          <div className="mb-2 flex items-center justify-between">
            <span className="text-xs font-semibold text-[#e2e8f0]">
              android-project/ ({files.length} files)
            </span>
            <a
              href="/api/download-android-zip"
              className="inline-flex items-center gap-1 rounded-md bg-[#1f6feb] px-2 py-1 text-[11px] font-semibold text-white hover:bg-[#317df0]"
            >
              <Download className="h-3 w-3" />
              ZIP
            </a>
          </div>
          <div className="relative">
            <Search className="pointer-events-none absolute top-2 left-2.5 h-3.5 w-3.5 text-[#64748b]" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter files..."
              className="w-full rounded-lg border border-[#28354f] bg-[#0f1522] py-1.5 pr-3 pl-8 text-xs text-white outline-none focus:border-[#66e0ff]"
            />
          </div>
        </div>

        <div className="max-h-[560px] overflow-y-auto p-2 space-y-0.5">
          {filteredFiles.map((file) => {
            const isSelected = file.path === selectedPath;
            return (
              <button
                key={file.path}
                type="button"
                onClick={() => setSelectedPath(file.path)}
                className={`flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-left transition ${
                  isSelected
                    ? 'bg-[#66e0ff]/15 text-[#66e0ff]'
                    : 'text-[#cbd5e1] hover:bg-[#1e2940]'
                }`}
              >
                <FileCode2 className="h-3.5 w-3.5 shrink-0 opacity-80" />
                <span className="min-w-0 flex-1 truncate font-mono text-[11px]">{file.path}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Code Viewer */}
      <div className="flex flex-col rounded-xl border border-[#28354f] bg-[#182032] lg:col-span-8">
        <div className="flex items-center justify-between gap-2 border-b border-[#28354f] px-4 py-3">
          <div className="min-w-0">
            <div className="truncate font-mono text-xs font-semibold text-[#66e0ff]">
              {activeFile?.path}
            </div>
            {activeFile && (
              <div className="text-[11px] text-[#9fb3c8]">
                {activeFile.content.split('\n').length} lines • {activeFile.size.toLocaleString()} bytes
              </div>
            )}
          </div>
          <button
            type="button"
            onClick={() => void handleCopy()}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-[#28354f] bg-[#0f1522] px-3 py-1.5 text-xs font-medium text-white hover:border-[#66e0ff]/60"
          >
            {copied ? (
              <>
                <Check className="h-3.5 w-3.5 text-[#3fb950]" />
                Copied
              </>
            ) : (
              <>
                <Copy className="h-3.5 w-3.5" />
                Copy file
              </>
            )}
          </button>
        </div>

        <pre className="max-h-[560px] flex-1 overflow-auto rounded-b-xl bg-[#0b0f19] p-4 font-mono text-[11.5px] leading-relaxed text-[#d6e4f0]">
          <code>{activeFile?.content}</code>
        </pre>
      </div>
    </div>
  );
};
