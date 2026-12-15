# ShortsMaker AI — Android YouTube Shorts 생성 앱

**언제 어디서나 손쉽게 AI 기술을 활용해 9:16 YouTube Shorts(1080×1920 MP4)를 자동 기획·편집·렌더링하는 네이티브 Android 앱**입니다.

## 핵심 기술 스택
- **UI / Language**: Kotlin 2.1, Jetpack Compose (Material 3 Dark Studio 테마)
- **Architecture**: Clean Architecture + MVVM (Hilt DI, Coroutines/Flow, Navigation Compose)
- **Media Engine**: **Android Jetpack Media3 `1.7.1`** (`media3-exoplayer`, `media3-transformer`, `media3-effect`, `media3-ui`, `media3-ui-compose`) — 지원 종료된 FFmpegKit 미사용
- **AI Pipeline**:
  - **Gemini Interactions REST API** (`v1beta/interactions`): Structured JSON Output(`gemini-4-hydrogen`)으로 시나리오 → 씬 분할·자막·내레이션·카메라 모션·이미지 프롬프트 자동 생성
  - **9:16 AI 이미지 생성**: 첨부 미디어가 부족한 씬을 `gemini-nano-banana-2.1` (`aspect_ratio: "9:16"`)로 자동 생성
  - **로컬 스마트 오프라인 모드**: API 키가 없어도 로컬 스토리보드 분할기 + 9:16 스튜디오 배경 생성기로 전 기능 즉시 테스트 가능
  - **TTS 음성 내레이션**: `TtsEngine` 인터페이스 + `AndroidTtsEngine`(`TextToSpeech.synthesizeToFile`)으로 씬별 타임라인 동기화 WAV 합성 및 오디오 믹싱

## 주요 기능
1. **Input Studio (`ui/input`)**
   - 빠른 시작 템플릿 4종, 시나리오 입력, 톤앤매너(5종), 목표 길이(15/30/45/60초) 선택
   - Photo Picker(`PickMultipleVisualMedia`)로 로컬 사진/영상 다중 첨부 + 메타데이터 자동 추출
   - BGM 오디오 파일 첨부, AI 이미지 자동 채우기 및 TTS 내레이션 토글, 최근 프로젝트 목록 관리
2. **AI Auto-Director (`data/ai`)**
   - 입력 시나리오와 첨부 미디어 메타데이터를 분석해 최적의 `ShortsProject` JSON 타임라인 자동 생성
3. **Interactive 9:16 Editor (`ui/editor`)**
   - 상단: Media3 `ExoPlayer` + 실시간 모션(Zoom/Pan/Ken Burns) + 라이브 한글 자막 오버레이 9:16 프리뷰
   - 중단: 길게 눌러 드래그 앤 드롭(Drag & Drop)으로 순서 변경 가능한 타임라인 씬 스트립, 씬 복제/삭제/추가
   - 하단 3탭 인스펙터:
     - **자막**: 텍스트 편집, 폰트 4종, 색상 프리셋, 크기 슬라이더, 배경 박스 토글, 상/중/하 위치, 전체 씬 일괄 적용
     - **클립·모션**: 이미지 재생 시간 슬라이더, 영상 구간 Dual-thumb `RangeSlider` 트리머, 카메라 모션 6종, 갤러리 교체 및 AI 이미지 재생성
     - **오디오·TTS**: 씬별 TTS 대사 편집 및 미리 듣기, BGM/원본 오디오/TTS 볼륨 믹서
4. **Export & Share (`media/ShortsRenderEngine.kt`, `ui/export`)**
   - `Media3 Transformer`로 **1080×1920(9:16), 30fps, H.264/AAC MP4** 백그라운드 렌더링 및 실시간 진행률 표시
   - GPU 카메라 모션(`MotionMatrixTransformation`), 고해상도 한글 자막 비트맵 오버레이(`SubtitleBitmapRenderer`), PCM 볼륨 믹서(`GainAudioProcessor`), 루핑 BGM 및 타임라인 정렬 TTS 합성
   - 완료 시 Android 갤러리(`Movies/ShortsMaker`) 자동 저장 및 YouTube Shorts / Android Share Sheet 즉시 공유

## 빌드 및 실행 방법
1. **Android Studio (Ladybug 이상, JDK 17, Android SDK 35)**에서 `F:\Workspace\Android_Project\ShortsMaker` 폴더를 엽니다.
2. (선택) 프로젝트 루트의 `local.properties`에 Gemini API 키를 추가하거나, 앱 실행 후 우측 상단 **설정(⚙)** 화면에서 직접 입력할 수 있습니다:
   ```properties
   GEMINI_API_KEY=your_google_ai_studio_api_key
   ```
3. Gradle Sync 후 Android 에뮬레이터 또는 실제 기기(Android 8.0 / API 26 이상)에서 실행합니다.
