import React from 'react';
import { CheckCircle2, Download, GitBranch, Laptop, Terminal } from 'lucide-react';
import { PARITY_ITEMS } from '../lib/parityData';

export const ParityView: React.FC = () => (
  <div className="rounded-xl border border-[#28354f] bg-[#182032] overflow-hidden">
    <div className="border-b border-[#28354f] px-5 py-4">
      <h2 className="text-base font-bold text-white">Python Source → Native Kotlin Parity</h2>
      <p className="mt-0.5 text-xs text-[#9fb3c8]">
        Exact behavioral mapping from <code className="font-mono text-[#66e0ff]">robdux_ps4_installer.py</code> to
        native Android code (no Python, Termux, or embedded web server).
      </p>
    </div>

    <div className="overflow-x-auto">
      <table className="w-full text-left text-xs">
        <thead className="border-b border-[#28354f] bg-[#0f1522] text-[#9fb3c8]">
          <tr>
            <th className="px-4 py-3 font-semibold">Feature</th>
            <th className="px-4 py-3 font-semibold">Original Python Behavior</th>
            <th className="px-4 py-3 font-semibold">Native Kotlin Implementation</th>
            <th className="px-4 py-3 font-semibold">File</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[#28354f]/70">
          {PARITY_ITEMS.map((item) => (
            <tr key={item.area} className="align-top hover:bg-[#1e2940]/50">
              <td className="whitespace-nowrap px-4 py-3 font-semibold text-white">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="h-3.5 w-3.5 shrink-0 text-[#3fb950]" />
                  {item.area}
                </div>
              </td>
              <td className="px-4 py-3 text-[#cbd5e1]">{item.pythonSource}</td>
              <td className="px-4 py-3 text-[#cbd5e1]">{item.kotlinNative}</td>
              <td className="whitespace-nowrap px-4 py-3 font-mono text-[11px] text-[#66e0ff]">
                {item.file}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
);

export const BuildGuideView: React.FC = () => (
  <div className="space-y-4">
    <div className="rounded-xl border border-[#e3b341]/35 bg-[#e3b341]/10 p-4 text-sm text-[#f4d47c]">
      <strong className="font-semibold text-white">Honest build status:</strong> This AI Studio container is a
      Node.js/Vite web environment without JDK 17, Android SDK 35, Gradle, or <code className="font-mono">adb</code>.
      The installable <code className="font-mono">app-debug.apk</code> binary cannot be compiled or device-tested here.
      Every native Kotlin, Jetpack Compose, Gradle, XML, test, and CI file is complete and ready to build via any of the
      three options below.
    </div>

    <div className="grid gap-4 md:grid-cols-3">
      <div className="rounded-xl border border-[#28354f] bg-[#182032] p-5 space-y-3">
        <div className="flex items-center gap-2 text-[#66e0ff]">
          <Laptop className="h-5 w-5" />
          <h3 className="font-semibold text-white">1. Android Studio</h3>
        </div>
        <ol className="list-decimal space-y-2 pl-4 text-xs leading-relaxed text-[#cbd5e1]">
          <li>Download and extract <code className="font-mono">ROBDUX-PS4-Installer-Android.zip</code>.</li>
          <li>Open the folder in Android Studio Ladybug (2024.2+) or newer.</li>
          <li>Let Gradle sync SDK 35 & Gradle 8.10.2 automatically.</li>
          <li>Click <strong className="text-white">Build → Build Bundle(s) / APK(s) → Build APK(s)</strong>.</li>
          <li>Install <code className="font-mono">app/build/outputs/apk/debug/app-debug.apk</code> on your phone.</li>
        </ol>
      </div>

      <div className="rounded-xl border border-[#28354f] bg-[#182032] p-5 space-y-3">
        <div className="flex items-center gap-2 text-[#3fb950]">
          <GitBranch className="h-5 w-5" />
          <h3 className="font-semibold text-white">2. GitHub Actions (Cloud Build)</h3>
        </div>
        <ol className="list-decimal space-y-2 pl-4 text-xs leading-relaxed text-[#cbd5e1]">
          <li>Push the extracted project folder to a GitHub repository.</li>
          <li>
            The included <code className="font-mono">.github/workflows/build-apk.yml</code> triggers automatically.
          </li>
          <li>It sets up JDK 17, Android SDK, and Gradle 8.10.2, runs unit tests, and compiles the APK.</li>
          <li>Download <code className="font-mono">ROBDUX-PS4-Installer-debug-apk</code> from the Actions tab.</li>
        </ol>
      </div>

      <div className="rounded-xl border border-[#28354f] bg-[#182032] p-5 space-y-3">
        <div className="flex items-center gap-2 text-[#8957e5]">
          <Terminal className="h-5 w-5" />
          <h3 className="font-semibold text-white">3. Gradle CLI</h3>
        </div>
        <p className="text-xs text-[#cbd5e1]">With JDK 17, Android SDK 35, and Gradle 8.10.2 installed:</p>
        <pre className="overflow-x-auto rounded-lg bg-[#0b0f19] p-3 font-mono text-[11px] text-[#d6e4f0]">
{`gradle testDebugUnitTest
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk`}
        </pre>
      </div>
    </div>

    <div className="flex items-center justify-between rounded-xl border border-[#28354f] bg-[#182032] p-4">
      <div>
        <div className="text-sm font-semibold text-white">Ready to compile?</div>
        <div className="text-xs text-[#9fb3c8]">
          ZIP contains all Gradle configs, manifests, Kotlin engines, Jetpack Compose UI, unit tests, and GitHub Actions workflow.
        </div>
      </div>
      <a
        href="/api/download-android-zip"
        className="inline-flex shrink-0 items-center gap-2 rounded-lg bg-[#1f6feb] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#317df0]"
      >
        <Download className="h-4 w-4" />
        Download Android Project ZIP
      </a>
    </div>
  </div>
);
