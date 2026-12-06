import React, { useEffect, useState } from 'react';
import { Download, ShieldAlert, Sparkles } from 'lucide-react';
import { assessmentMarkdownUrl, fetchAssessment } from '../services/api';

// 모든 문자열은 JSX 텍스트로만 렌더링한다 (dangerouslySetInnerHTML 금지).
// AI 출력에는 악성코드가 심은 문자열이 섞여 돌아올 수 있기 때문이다.

const SEVERITY_STYLES = {
  CRITICAL: 'bg-red-600/30 text-red-200 border-red-500/60',
  HIGH: 'bg-orange-500/20 text-orange-200 border-orange-500/50',
  MEDIUM: 'bg-yellow-500/20 text-yellow-200 border-yellow-500/40',
  LOW: 'bg-sky-500/20 text-sky-200 border-sky-500/40',
  INFO: 'bg-white/10 text-gray-300 border-white/20',
};

const PRIORITY_LABELS = {
  IMMEDIATE: '즉시 조치',
  SHORT_TERM: '단기 (수 주 내)',
  LONG_TERM: '장기 (체계 개선)',
};

const POLL_MS = 5000;

const SeverityBadge = ({ severity }) => (
  <span className={`rounded-full border px-2 py-0.5 text-xs font-semibold ${SEVERITY_STYLES[severity] || SEVERITY_STYLES.INFO}`}>
    {severity}
  </span>
);

export default function AiAssessmentSection({ runId }) {
  const [state, setState] = useState({ loading: true, data: null, error: null });

  useEffect(() => {
    let cancelled = false;
    let timer = null;

    const load = async () => {
      try {
        const data = await fetchAssessment(runId);
        if (cancelled) return;
        setState({ loading: false, data, error: null });
        // 점검 중이면 완료될 때까지 주기적으로 다시 확인한다.
        if (data?.status === 'PENDING') {
          timer = setTimeout(load, POLL_MS);
        }
      } catch (err) {
        if (!cancelled) setState({ loading: false, data: null, error: err.message });
      }
    };

    setState({ loading: true, data: null, error: null });
    load();
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [runId]);

  const { loading, data, error } = state;
  const result = data?.assessment;

  return (
    <div className="rounded-2xl border border-fuchsia-400/30 bg-fuchsia-500/5 p-5">
      <div className="mb-3 flex flex-wrap items-center gap-3">
        <h3 className="flex items-center gap-2 text-lg font-semibold text-fuchsia-200">
          <Sparkles className="h-5 w-5" />
          AI 보안 점검
        </h3>
        {data?.overallSeverity && <SeverityBadge severity={data.overallSeverity} />}
        {data?.status === 'COMPLETED' && (
          <a
            href={assessmentMarkdownUrl(runId)}
            className="ml-auto flex items-center gap-1.5 rounded-full bg-white/10 px-3 py-1.5 text-sm transition-colors hover:bg-white/20"
          >
            <Download className="h-4 w-4" />
            리포트 (.md)
          </a>
        )}
      </div>

      {loading ? (
        <p className="text-sm text-gray-400">불러오는 중...</p>
      ) : error ? (
        <p className="text-sm text-red-300">{error}</p>
      ) : !data ? (
        <p className="text-sm text-gray-500">
          아직 점검 결과가 없습니다. 텔레메트리가 수집되면 자동으로 생성됩니다 (백엔드에서 AI 점검이 켜져 있을 때).
        </p>
      ) : data.status === 'PENDING' ? (
        <p className="animate-pulse text-sm text-fuchsia-200">AI가 이벤트 {data.eventCount}개를 점검하는 중입니다...</p>
      ) : data.status === 'REFUSED' ? (
        <p className="text-sm text-yellow-200">
          모델이 이 실행에 대한 점검을 거절했습니다. 위의 규칙 기반 리포트는 그대로 유효합니다.
          {data.failureReason && <span className="mt-1 block text-xs text-gray-400">{data.failureReason}</span>}
        </p>
      ) : data.status === 'FAILED' ? (
        <p className="text-sm text-red-300">{data.failureReason || 'AI 점검에 실패했습니다.'}</p>
      ) : result ? (
        <div className="space-y-5">
          <p className="whitespace-pre-line leading-relaxed text-gray-200">{result.summary}</p>

          <div>
            <p className="mb-2 text-sm font-medium text-gray-400">발견 사항 ({result.findings.length})</p>
            <ul className="space-y-2">
              {result.findings.map((f, idx) => (
                <li key={idx} className="rounded-xl border border-white/10 bg-black/20 p-3">
                  <div className="flex flex-wrap items-center gap-2">
                    <SeverityBadge severity={f.severity} />
                    <span className="font-medium">{f.title}</span>
                    {(f.attackTechniqueIds || []).map((t) => (
                      <span key={t} className="font-mono text-xs text-indigo-300">{t}</span>
                    ))}
                  </div>
                  <p className="mt-1.5 text-sm text-gray-300">{f.explanation}</p>
                  {f.evidenceEventIds?.length > 0 && (
                    <p className="mt-1 font-mono text-xs text-gray-500">
                      근거 이벤트: {f.evidenceEventIds.map((id) => `#${id}`).join(', ')}
                    </p>
                  )}
                </li>
              ))}
            </ul>
          </div>

          <div>
            <p className="mb-2 text-sm font-medium text-gray-400">보안 권고</p>
            {Object.keys(PRIORITY_LABELS).map((priority) => {
              const group = result.recommendations.filter((r) => r.priority === priority);
              if (group.length === 0) return null;
              return (
                <div key={priority} className="mb-3">
                  <p className="mb-1 text-xs font-semibold uppercase tracking-wide text-fuchsia-300">{PRIORITY_LABELS[priority]}</p>
                  <ul className="space-y-1.5">
                    {group.map((r, idx) => (
                      <li key={idx} className="text-sm">
                        <span className="font-medium text-gray-100">{r.action}</span>
                        <span className="block text-gray-400">{r.rationale}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              );
            })}
          </div>

          {result.injectionAttempts.length > 0 && (
            <div className="rounded-xl border border-red-500/40 bg-red-500/10 p-3">
              <p className="mb-1 flex items-center gap-2 text-sm font-semibold text-red-200">
                <ShieldAlert className="h-4 w-4" />
                AI 조작 시도 탐지 ({result.injectionAttempts.length})
              </p>
              <ul className="space-y-1 text-sm text-red-100/90">
                {result.injectionAttempts.map((a, idx) => (
                  <li key={idx}>
                    <span className="font-mono text-xs">#{a.eventId}</span> {a.description}
                  </li>
                ))}
              </ul>
            </div>
          )}

          <p className="text-xs text-gray-500">
            AI가 작성한 해설입니다. ATT&CK 기법 판정은 서버의 규칙 엔진이 내립니다. · {data.model}
          </p>
        </div>
      ) : null}
    </div>
  );
}
