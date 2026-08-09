export const DEFAULT_SCENARIO_ID = 'ransomware';

export const SCENARIOS = [
  {
    id: 'worm',
    icon: '🐛',
    name: 'Worm',
    stageTitle: '웜 감염 패턴',
    stageDescription:
      '스스로를 복제하여 네트워크를 통해 다른 컴퓨터로 빠르게 퍼져나가며, 사용자의 특별한 조치 없이도 시스템에 침투합니다. 웜은 이메일 첨부파일, 메신저 링크, 또는 운영체제나 소프트웨어의 보안 취약점을 통해 전파될 수 있습니다.',
    baitFile: { name: '사진앨범_공유.zip', icon: '📁' },
  },
  {
    id: 'trojan',
    icon: '🐴',
    name: 'Trojan',
    stageTitle: '트로이목마 침투 경로',
    stageDescription:
      '정상적인 프로그램이나 파일로 위장하여 사용자가 직접 다운로드하고 실행하도록 유도하며, 실행되는 순간 악성 행위를 시작합니다. 트로이 목마는 악성코드를 추가로 설치하거나, 해커가 시스템에 원격으로 접근할 수 있는 뒷문(백도어)을 만들기도 합니다.',
    baitFile: { name: '유용한_프로그램.exe', icon: '💿' },
  },
  {
    id: 'spyware',
    icon: '👁️',
    name: 'Spyware',
    stageTitle: '스파이웨어 데이터 흐름',
    stageDescription:
      '사용자가 모르는 사이에 컴퓨터에 설치되어 인터넷 사용 습관, 개인 정보, 금융 정보 등을 몰래 수집하고 외부로 전송합니다. 주로 무료 소프트웨어를 설치할 때 함께 끼워져 들어오는 경우가 많습니다.',
    baitFile: { name: '화면보호기_설치.scr', icon: '🖼️' },
  },
  {
    id: 'ransomware',
    icon: '🔒',
    name: 'Ransomware',
    stageTitle: '랜섬웨어 암호화 과정',
    stageDescription:
      '컴퓨터의 중요한 파일들을 암호화하여 사용할 수 없게 만든 뒤, 이를 해결해주는 대가로 금전을 요구하는 악성코드입니다. 이메일 첨부파일을 열거나, 악성 광고를 클릭하거나, 감염된 웹사이트를 방문하는 것만으로도 감염될 수 있습니다.',
    baitFile: { name: '업무수정요청.docx', icon: '📄' },
  },
];

export const SCENARIO_BY_ID = SCENARIOS.reduce((lookup, scenario) => {
  lookup[scenario.id] = scenario;
  return lookup;
}, {});
