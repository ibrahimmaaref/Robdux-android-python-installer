import { useState } from 'react';
import { Code2, Download, Hammer, Layers, ShieldAlert, Wrench } from 'lucide-react';
import { InstallerWorkbench } from './components/InstallerWorkbench';
import { SourceExplorer } from './components/SourceExplorer';
import { BuildGuideView, ParityView } from './components/ParityAndBuild';

type Tab = 'workbench' | 'source' | 'parity' | 'build';

export default function App() {
  const [tab, setTab] = useState<Tab>('workbench');
  const [lang, setLang] = useState<'en' | 'sv'>('en');

  const tabs: { id: Tab; label: string; icon: typeof Wrench }[] = [
    { id: 'workbench', label: 'Inspector & Preview', icon: Wrench },
    { id: 'source', label: 'Android Source', icon: Code2 },
    { id: 'parity', label: 'Python Parity', icon: Layers },
    { id: 'build', label: 'Build APK Guide', icon: Hammer },
  ];

  return (
    <div className="min-h-screen bg-[#111622] text-[#e2e8f0]">
      {/* Top Bar */}
      <header className="sticky top-0 z-20 border-b border-[#28354f] bg-[#111622]/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#66e0ff]/40 bg-[#182032]">
              <div className="h-4 w-4 rotate-45 border-[3px] border-[#66e0ff]" />
            </div>
            <div>
              <h1 className="text-base font-bold leading-tight text-white">
                ROBDUX <span className="text-[#66e0ff]">PS4 Installer</span>
              </h1>
              <div className="text-[11px] text-[#9fb3c8]">
                Kotlin + Jetpack Compose • Native Android Project
              </div>
            </div>
          </div>

          <a
            href="/api/download-android-zip"
            className="inline-flex items-center gap-2 rounded-lg bg-[#1f6feb] px-4 py-2 text-xs font-semibold text-white shadow-sm transition hover:bg-[#317df0]"
          >
            <Download className="h-4 w-4" />
            Download Android Project ZIP
          </a>
        </div>

        {/* Navigation Tabs */}
        <div className="mx-auto flex max-w-7xl gap-1 overflow-x-auto px-4 sm:px-6">
          {tabs.map((item) => {
            const Icon = item.icon;
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setTab(item.id)}
                className={`inline-flex shrink-0 items-center gap-2 border-b-2 px-3.5 py-2.5 text-xs font-semibold transition ${
                  active
                    ? 'border-[#66e0ff] text-[#66e0ff]'
                    : 'border-transparent text-[#9fb3c8] hover:text-white'
                }`}
              >
                <Icon className="h-3.5 w-3.5" />
                {item.label}
              </button>
            );
          })}
        </div>
      </header>

      {/* Main Content */}
      <main className="mx-auto max-w-7xl px-4 py-5 sm:px-6 space-y-5">
        {/* Transparent Capability Banner */}
        <div className="flex flex-col gap-2 rounded-xl border border-[#28354f] bg-[#182032] px-4 py-3 text-xs text-[#cbd5e1] sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-start gap-2.5">
            <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-[#e3b341]" />
            <span>
              <strong className="font-semibold text-white">APK Build Notice:</strong> This web workspace does not include
              JDK 17, Android SDK, or Gradle, so an installable <code className="font-mono text-[#66e0ff]">.apk</code>{' '}
              cannot be compiled here. The full native Kotlin + Jetpack Compose project (with GitHub Actions APK build
              workflow & unit tests) is ready to inspect and download above.
            </span>
          </div>
          <button
            type="button"
            onClick={() => setTab('build')}
            className="shrink-0 text-left font-semibold text-[#66e0ff] hover:underline sm:text-right"
          >
            How to build →
          </button>
        </div>

        {tab === 'workbench' && (
          <InstallerWorkbench
            lang={lang}
            onToggleLang={() => setLang((prev) => (prev === 'en' ? 'sv' : 'en'))}
          />
        )}
        {tab === 'source' && <SourceExplorer />}
        {tab === 'parity' && <ParityView />}
        {tab === 'build' && <BuildGuideView />}
      </main>
    </div>
  );
}
