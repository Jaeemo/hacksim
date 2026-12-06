import { API_BASE_URL, API_KEY } from '../config/appConfig';

export const startSimulation = async (scenarioId) => {
  const response = await fetch(`${API_BASE_URL}/api/start-simulation/${scenarioId}`, {
    method: 'POST',
    headers: { 'X-API-Key': API_KEY },
  });

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.message || `백엔드 서버 응답 실패 (Status: ${response.status})`);
  }

  return data;
};

export const fetchRuns = async () => {
  const response = await fetch(`${API_BASE_URL}/api/runs`);

  if (!response.ok) {
    throw new Error(`감사 로그 조회 실패 (Status: ${response.status})`);
  }

  return response.json();
};

export const fetchReport = async (runId) => {
  const response = await fetch(`${API_BASE_URL}/api/runs/${runId}/report`);
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.message || `분석 리포트 조회 실패 (Status: ${response.status})`);
  }

  return data;
};

// AI 보안 점검: 텔레메트리 수집 후 백엔드가 자동으로 생성한다. 아직 없으면(404) null.
export const fetchAssessment = async (runId) => {
  const response = await fetch(`${API_BASE_URL}/api/runs/${runId}/assessment`);

  if (response.status === 404) {
    return null;
  }

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.message || `AI 점검 결과 조회 실패 (Status: ${response.status})`);
  }

  return data;
};

export const assessmentMarkdownUrl = (runId) => `${API_BASE_URL}/api/runs/${runId}/assessment/markdown`;
