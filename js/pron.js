/*
 * 소리 내어 읽기 전에 글을 '들리는 대로' 고친다: 표준 발음법(국립국어원)의 규칙 가운데 음성 엔진이 글자만 보고는
 * 알 수 없는 것들과, 낭독할 때의 띄어 읽기(쉼). 자막은 그대로 두고 소리에만 쓴다.
 * 서버 녹음(tools/tts.js), 웹 화면(js/app.js), 안드로이드 폰 음성(Pron.java)이 모두 같은 규칙을 쓴다
 * (tests/fixtures/pron.json으로 두 쪽 결과를 맞춰 본다). 어떤 목소리를 고르든 읽는 법은 같다.
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.Pron = factory();
})(typeof self !== 'undefined' ? self : this, function () {
  // 규칙을 바꾸면 올린다: 서버가 예전 규칙으로 녹음해 둔 파일을 다시 녹음한다
  const VERSION = 13;

  // [쓴 글, 소리, 뒤에 오면 바꾸지 않는 말]. 낱말 첫머리에서만 찾는다 (재평가처럼 앞에 붙은 말은 그대로)
  // 제26·28항 경음화(한자어 ㄹ 뒤 ㄷㅅㅈ, 사이시옷 없는 사잇소리), 제29항 ㄴ첨가
  const WORDS = [
    // 값 가(價): 대가를 [대까를]. 대가의·대가들(大家, 거장)은 [대가]
    ['대가', '대까', '의|들'], ['주가', '주까', ''], ['물가', '물까', ''], ['유가', '유까', '족|증'], ['원가', '원까', '량'],
    ['단가', '단까', ''], ['정가', '정까', ''], ['평가', '평까', ''], ['저가', '저까', ''], ['고가', '고까', '도로|차도'],
    ['시가총액', '시까총액', ''], ['분양가', '분양까', ''], ['공시가', '공시까', ''], ['매매가', '매매까', ''],
    ['거래가', '거래까', '격'], ['실거래가', '실거래까', '격'], ['판매가', '판매까', '격'], ['공급가', '공급까', '격'], ['낙찰가', '낙찰까', ''],
    // 일 건(件), 셈 수(數), 열매·과목 과(果·科)
    ['사건', '사껀', ''], ['조건', '조껀', ''], ['요건', '요껀', ''], ['안건', '안껀', ''], ['여건', '여껀', ''], ['인건비', '인껀비', ''],
    ['건수', '건쑤', ''], ['점수', '점쑤', ''], ['개수', '개쑤', ''], ['성과', '성꽈', ''],
    ['내과', '내꽈', ''], ['외과', '외꽈', ''], ['안과', '안꽈', '\\s*밖'], ['치과', '치꽈', ''],
    // 점 점(點): 상점·지점 같은 가게는 [점]이라 넣지 않는다
    ['장점', '장쩜', ''], ['단점', '단쩜', ''], ['초점', '초쩜', ''], ['쟁점', '쟁쩜', ''], ['관점', '관쩜', ''], ['요점', '요쩜', ''],
    ['허점', '허쩜', ''], ['시점', '시쩜', ''], ['맹점', '맹쩜', ''], ['강점', '강쩜', '기'], ['논점', '논쩜', ''], ['결점', '결쩜', ''],
    ['정점', '정쩜', ''], ['기점', '기쩜', ''], ['문제점', '문제쩜', ''], ['공통점', '공통쩜', ''], ['차이점', '차이쩜', ''],
    ['개선점', '개선쩜', ''], ['한계점', '한계쩜', ''], ['출발점', '출발쩜', ''], ['교차점', '교차쩜', ''],
    // 글자·기운
    ['글자', '글짜', ''], ['문자', '문짜', ''], ['한자', '한짜', '리'], ['인기', '인끼', '척'], ['일자리', '일짜리', ''],
    // 한자어 ㄹ 받침 뒤 ㄷ·ㅅ·ㅈ (제26항)
    ['갈등', '갈뜽', ''], ['발전', '발쩐', ''], ['발생', '발쌩', ''], ['발동', '발똥', ''], ['출동', '출똥', ''], ['출시', '출씨', ''],
    ['출석', '출썩', ''], ['결정', '결쩡', ''], ['결제', '결쩨', ''], ['결산', '결싼', ''], ['실적', '실쩍', ''], ['실제', '실쩨', ''],
    ['실시', '실씨', ''], ['실장', '실짱', ''], ['일정', '일쩡', ''], ['일시', '일씨', ''], ['활동', '활똥', ''], ['절실', '절씰', ''],
    ['물질', '물찔', ''], ['열대', '열때', ''], ['몰수', '몰쑤', ''], ['절도', '절또', ''], ['말살', '말쌀', ''], ['열정', '열쩡', ''],
    // 법 법(法): 방법·해법은 [법]
    ['헌법', '헌뻡', ''], ['불법', '불뻡', ''], ['위법', '위뻡', ''], ['형법', '형뻡', ''], ['민법', '민뻡', ''], ['편법', '편뻡', ''],
    ['탈법', '탈뻡', ''], ['상법', '상뻡', ''], ['세법', '세뻡', ''], ['문법', '문뻡', ''], ['입법', '입뻡', ''], ['수법', '수뻡', ''],
    ['특별법', '특별뻡', ''], ['특검법', '특검뻡', ''],
    // 세금 세(稅): 상승세·강세(勢)는 [세]라 넣지 않는다
    ['재산세', '재산쎄', ''], ['부가세', '부가쎄', ''], ['종부세', '종부쎄', ''], ['양도세', '양도쎄', ''], ['법인세', '법인쎄', ''],
    ['증여세', '증여쎄', ''], ['주민세', '주민쎄', ''],
    // 증세 증(症·證)
    ['신분증', '신분쯩', ''], ['후유증', '후유쯩', ''], ['우울증', '우울쯩', ''], ['면허증', '면허쯩', ''], ['합병증', '합뼝쯩', ''], ['감염증', '감염쯩', ''],
    // ㄴ첨가 (제29항)
    ['휘발유', '휘발류', ''], ['식용유', '식용뉴', ''], ['국민연금', '국민년금', ''], ['색연필', '생년필', ''], ['한여름', '한녀름', ''],
    ['담요', '담뇨', ''], ['영업용', '영업뇽', ''], ['일일이', '일리리', ''], ['산업용', '산업뇽', ''], ['가정용', '가정뇽', ''], ['상업용', '상업뇽', ''],
    // 받침 뒤 실질형태소의 모음: 대표음으로 바꾼 뒤 넘겨 읽는다 (제15항)
    ['몇 월', '며둴', ''], ['맛없', '마덥', ''], ['겉옷', '거돋', ''], ['헛웃음', '허두슴', ''], ['값어치', '가버치', ''],
  ];

  // 로마자 약어: 그 말을 쓰는 나라에서 읽는 대로. 낱말처럼 읽는 약어(나토·나사)와 상표·영어 낱말은 표에서,
  // 나머지 대문자 약어(GDP, CEO)는 알파벳 이름을 이어 읽는다. 뒤에 숫자가 붙은 모델명(GPT-4, HBM3E)은 엔진에 맡긴다.
  const LATIN = [
    ['COVID-19', '코비드 일구'], ['OPEC+', '오펙 플러스'], ['K-POP', '케이팝'], ['K-pop', '케이팝'], ['Wi-Fi', '와이파이'], ['WiFi', '와이파이'],
    ['ChatGPT', '챗지피티'], ['OpenAI', '오픈에이아이'], ['LiDAR', '라이다'], ['REITs', '리츠'], ['Nasdaq', '나스닥'],
    ['NASA', '나사'], ['NATO', '나토'], ['FIFA', '피파'], ['UEFA', '유에파'], ['UNESCO', '유네스코'], ['UNICEF', '유니세프'], ['OPEC', '오펙'],
    ['APEC', '에이펙'], ['ASEAN', '아세안'], ['NAFTA', '나프타'], ['BRICS', '브릭스'], ['QUAD', '쿼드'], ['AUKUS', '오커스'], ['IPEF', '아이펙'],
    ['RCEP', '알셉'], ['THAAD', '사드'], ['COP', '콥'], ['CITES', '사이테스'], ['NEOM', '네옴'], ['NIMBY', '님비'], ['PIMFY', '핌피'],
    ['AIDS', '에이즈'], ['SARS', '사스'], ['MERS', '메르스'], ['COVID', '코비드'], ['NASDAQ', '나스닥'], ['KOSPI', '코스피'], ['KOSDAQ', '코스닥'],
    ['KOTRA', '코트라'], ['KOICA', '코이카'], ['KORAIL', '코레일'], ['KEPCO', '켑코'], ['KOGAS', '코가스'], ['POSCO', '포스코'], ['KAIST', '카이스트'],
    ['POSTECH', '포스텍'], ['UNIST', '유니스트'], ['DGIST', '디지스트'], ['GIST', '지스트'], ['KIST', '키스트'], ['KAI', '카이'], ['HYBE', '하이브'],
    // 낱말로 읽는 회사·브랜드 이름 (KIA는 케이아이에이가 아니라 기아, 2026-10-18 주인 지적)
    ['KIA', '기아'], ['HYUNDAI', '현대'], ['SAMSUNG', '삼성'], ['LOTTE', '롯데'], ['HANWHA', '한화'], ['DAEWOO', '대우'], ['KOREA', '코리아'], ['NVIDIA', '엔비디아'], ['TESLA', '테슬라'], ['INTEL', '인텔'], ['IKEA', '이케아'], ['LEGO', '레고'], ['META', '메타'], ['UBER', '우버'], ['NIKE', '나이키'], ['ADIDAS', '아디다스'], ['ZARA', '자라'], ['DISNEY', '디즈니'], ['TOYOTA', '도요타'], ['HONDA', '혼다'], ['NISSAN', '닛산'], ['AUDI', '아우디'], ['VOLVO', '볼보'], ['FORD', '포드'], ['JEEP', '지프'], ['SONY', '소니'],
    ['NAVER', '네이버'], ['KAKAO', '카카오'], ['OLED', '올레드'], ['AMOLED', '아몰레드'], ['DRAM', '디램'], ['SRAM', '에스램'], ['NAND', '낸드'],
    ['RAM', '램'], ['ROM', '롬'], ['LAN', '랜'], ['PIN', '핀'], ['ARM', '암'], ['SPAC', '스팩'], ['REIT', '리츠'], ['ADAS', '에이다스'], ['SWIFT', '스위프트'],
    ['NEET', '니트'], ['EZ', '이지'], ['YOLO', '욜로'], ['FOMO', '포모'], ['VS', '대'],
    ['POP', '팝'], ['NEWS', '뉴스'], ['SHOW', '쇼'], ['LIVE', '라이브'], ['BEST', '베스트'], ['NEW', '뉴'], ['TOP', '톱'], ['PLUS', '플러스'], ['PRO', '프로'],
    ['MAX', '맥스'], ['ULTRA', '울트라'], ['FOLD', '폴드'], ['FLIP', '플립'], ['MINI', '미니'], ['AIR', '에어'], ['PAY', '페이'], ['NO', '노'], ['ON', '온'],
    ['OFF', '오프'], ['KING', '킹'], ['STAR', '스타'], ['BANK', '뱅크'], ['ONE', '원'], ['GO', '고'], ['UP', '업'], ['YES', '예스'], ['HOT', '핫'], ['BIG', '빅'], ['EDGE', '엣지'],
    // 숫자와 붙은 말은 영어로 (파이브지, 지세븐). G20은 우리 방송에서 지이십
    ['2D', '투디'], ['3D', '쓰리디'], ['4D', '포디'], ['3G', '쓰리지'], ['4G', '포지'], ['5G', '파이브지'], ['6G', '식스지'], ['4K', '포케이'], ['8K', '에잇케이'],
    ['G2', '지투'], ['G7', '지세븐'], ['G8', '지에잇'], ['G20', '지이십'],
  ];
  // 알파벳 이름은 우리 방송에서 실제로 읽는 소리로 (C 씨, R 알, Z 제트)
  const ABC = ['에이', '비', '씨', '디', '이', '에프', '지', '에이치', '아이', '제이', '케이', '엘', '엠', '엔', '오', '피', '큐', '알', '에스', '티', '유', '브이', '더블유', '엑스', '와이', '제트'];
  // 최근 10년 신문·방송에 자주 나온 영문 약어·이름·단위 (2026-10-26 주인 요청: 약어·단위를 엉터리로 읽었다)
  // <사전: data/pron-dict.json에서 tools/pron-dict.js가 만든다. 손으로 고치지 말 것>
  const DICT_WORDS = [
    ["Mato Grosso do Sul", "마투그로수두술"], ["Nakhon Ratchasima", "나콘랏차시마"], ["Rio Grande do Sul", "히우그란지두술"], ["Champions League", "챔피언스리그"], ["Ciudad de México", "멕시코"], ["Dutch Fertilizer", "더치 퍼틸라이저"],
    ["Kyiv Independent", "키이우 인디펜던트"], ["Ubon Ratchathani", "우본랏차타니"], ["GlobalFoundries", "글로벌파운드리스"], ["Massey Ferguson", "매시 퍼거슨"], ["Pham Minh Chinh", "팜 민 찐"], ["Phạm Minh Chính", "팜 민 찐"],
    ["Andhra Pradesh", "안드라프라데시"], ["Inner Mongolia", "네이멍구"], ["KVK-Sepahijala", "케이브이케이 세파히잘라"], ["Madhya Pradesh", "마디아프라데시"], ["Premier League", "프리미어리그"], ["Rio de Janeiro", "리우데자네이루"],
    ["Rosselkhozbank", "로스셀호스방크"], ["Santa Catarina", "산타카타리나"], ["Silicon Valley", "실리콘밸리"], ["AgriSolutions", "애그리솔루션스"], ["ArcelorMittal", "아르셀로미탈"], ["Bankman-Fried", "뱅크먼프리드"],
    ["Biostimulants", "바이오스티뮬런트"], ["Breakingviews", "브레이킹뷰스"], ["Buon Ma Thuot", "부온마투옷"], ["Buôn Ma Thuột", "부온마투옷"], ["DSM-Firmenich", "디에스엠 피르메니히"], ["Druckenmiller", "드러켄밀러"],
    ["Louis Dreyfus", "루이 드레퓌스"], ["Mercedes-Benz", "메르세데스벤츠"], ["MicroStrategy", "마이크로스트래티지"], ["Uttar Pradesh", "우타르프라데시"], ["biostimulants", "바이오스티뮬런트"], ["von der Leyen", "폰데어라이엔"],
    ["Abhiyan-Rabi", "아비얀 라비"], ["Agribusiness", "애그리비즈니스"], ["Agricultural", "애그리컬처럴"], ["Biostimulant", "바이오스티뮬런트"], ["Buenos Aires", "부에노스아이레스"], ["Character.AI", "캐릭터에이아이"],
    ["GLOBALG.A.P.", "글로벌갭"], ["GlobalG.A.P.", "글로벌갭"], ["Golden Globe", "골든글로브"], ["Heilongjiang", "헤이룽장"], ["Hugging Face", "허깅페이스"], ["Lai Ching-te", "라이칭더"],
    ["Minas Gerais", "미나스제라이스"], ["Nippon Steel", "일본제철"], ["Novo Nordisk", "노보노디스크"], ["PetroVietnam", "페트로베트남"], ["Saudi Arabia", "사우디아라비아"], ["Technologies", "테크놀로지스"],
    ["Tokio Marine", "도쿄해상"], ["Westinghouse", "웨스팅하우스"], ["World Series", "월드시리즈"], ["biostimulant", "바이오스티뮬런트"], ["Agriculture", "애그리컬처"], ["Antigravity", "안티그래비티"],
    ["AstraZeneca", "아스트라제네카"], ["BABYMONSTER", "베이비몬스터"], ["Belaruskali", "벨라루스칼리"], ["Beyond Meat", "비욘드미트"], ["Blue Origin", "블루오리진"], ["Bridgestone", "브리지스톤"],
    ["Bridgewater", "브리지워터"], ["Burevestnik", "부레베스트니크"], ["Capital One", "캐피털원"], ["Caterpillar", "캐터필러"], ["China Daily", "차이나데일리"], ["Corporation", "코퍼레이션"],
    ["Electronics", "일렉트로닉스"], ["FERTILIZERS", "퍼틸라이저스"], ["Fertilisers", "퍼틸라이저스"], ["Fertilizers", "퍼틸라이저스"], ["Golden Dome", "골든돔"], ["Groundswell", "그라운드스웰"],
    ["Guadalajara", "과달라하라"], ["Ho Chi Minh", "호찌민"], ["Hyperliquid", "하이퍼리퀴드"], ["Hồ Chí Minh", "호찌민"], ["Kim Jong Un", "김정은"], ["Kim Jong-un", "김정은"],
    ["Kim Yo Jong", "김여정"], ["Kim Yo-jong", "김여정"], ["Kraft Heinz", "크래프트 하인즈"], ["LE SSERAFIM", "르세라핌"], ["Lamborghini", "람보르기니"], ["Maharashtra", "마하라슈트라"],
    ["Mato Grosso", "마투그로수"], ["Montpellier", "몽펠리에"], ["Netherlands", "네덜란드"], ["New Holland", "뉴홀랜드"], ["Paetongtarn", "패통탄"], ["Paralympics", "패럴림픽"],
    ["Philippines", "필리핀"], ["PlayStation", "플레이스테이션"], ["Real Madrid", "레알 마드리드"], ["Super Micro", "슈퍼마이크로"], ["Thai Nguyen", "타이응우옌"], ["Thái Nguyên", "타이응우옌"],
    ["Trichoderma", "트리코더마"], ["Tuyen Quang", "뚜옌꽝"], ["Tuyên Quang", "뚜옌꽝"], ["Wall Street", "월스트리트"], ["West Bengal", "서벵골"], ["White House", "백악관"],
    ["Xiaohongshu", "샤오훙수"], ["อุบลราชธานี", "우본랏차타니"], ["Al Jazeera", "알자지라"], ["AliExpress", "알리익스프레스"], ["Bangladesh", "방글라데시"], ["Binh Duong", "빈즈엉"],
    ["Binh Phuoc", "빈프억"], ["Binh Thuan", "빈투언"], ["Blackstone", "블랙스톤"], ["Bundesliga", "분데스리가"], ["Bình Dương", "빈즈엉"], ["Bình Phước", "빈프억"],
    ["Bình Thuận", "빈투언"], ["California", "캘리포니아"], ["Changjiang", "창장"], ["Chiang Mai", "치앙마이"], ["Chiang Rai", "치앙라이"], ["CloudFlare", "클라우드플레어"],
    ["Cloudflare", "클라우드플레어"], ["Coromandel", "코로만델"], ["Cybertruck", "사이버트럭"], ["Databricks", "데이터브릭스"], ["ElevenLabs", "일레븐랩스"], ["Elevenlabs", "일레븐랩스"],
    ["Enza Zaden", "엔자 자덴"], ["ExxonMobil", "엑손모빌"], ["Fertiglobe", "퍼티글로브"], ["Fertilizer", "퍼틸라이저"], ["Greenpeace", "그린피스"], ["HyperCLOVA", "하이퍼클로바"],
    ["Ivy League", "아이비리그"], ["John Deere", "존디어"], ["Kalimantan", "칼리만탄"], ["Kien Giang", "끼엔장"], ["Kiên Giang", "끼엔장"], ["Mastercard", "마스터카드"],
    ["McDonald's", "맥도날드"], ["Midjourney", "미드저니"], ["New Mexico", "뉴멕시코"], ["Ninh Thuan", "닌투언"], ["Ninh Thuận", "닌투언"], ["NotebookLM", "노트북엘엠"],
    ["Perplexity", "퍼플렉시티"], ["Pezeshkian", "페제시키안"], ["Phosphates", "포스페이츠"], ["Prudential", "푸르덴셜"], ["Quang Binh", "꽝빈"], ["Quang Ngai", "꽝응아이"],
    ["Quang Ninh", "꽝닌"], ["Quảng Bình", "꽝빈"], ["Quảng Ngãi", "꽝응아이"], ["Quảng Ninh", "꽝닌"], ["Rebellions", "리벨리온"], ["Rijk Zwaan", "레이크 즈반"],
    ["Rocket Lab", "로켓랩"], ["Salesforce", "세일즈포스"], ["ServiceNow", "서비스나우"], ["SharkNinja", "샤크닌자"], ["Skullcandy", "스컬캔디"], ["Smithfield", "스미스필드"],
    ["Snapdragon", "스냅드래곤"], ["Squid Game", "오징어 게임"], ["Stablecoin", "스테이블코인"], ["Starshield", "스타실드"], ["Stellantis", "스텔란티스"], ["Strasbourg", "스트라스부르"],
    ["Stray Kids", "스트레이 키즈"], ["Super Bowl", "슈퍼볼"], ["Supermicro", "슈퍼마이크로"], ["Tamil Nadu", "타밀나두"], ["TechCrunch", "테크크런치"], ["TerraPower", "테라파워"],
    ["Tien Giang", "띠엔장"], ["Tiền Giang", "띠엔장"], ["Volkswagen", "폭스바겐"], ["Washington", "워싱턴"], ["Xi Jinping", "시진핑"], ["Yogyakarta", "욕야카르타"],
    ["Zuckerberg", "저커버그"], ["stablecoin", "스테이블코인"], ["นครราชสีมา", "나콘랏차시마"], ["Abenomics", "아베노믹스"], ["Accenture", "액센츄어"], ["AgriStack", "애그리스택"],
    ["Ajinomoto", "아지노모토"], ["AlphaFold", "알파폴드"], ["Anthropic", "앤트로픽"], ["Antioquia", "안티오키아"], ["Argentina", "아르헨티나"], ["Australia", "호주"],
    ["Avalanche", "아발란체"], ["BLACKPINK", "블랙핑크"], ["Bac Giang", "박장"], ["Bangalore", "벵갈루루"], ["Barcelona", "바르셀로나"], ["Bengaluru", "벵갈루루"],
    ["Berkshire", "버크셔"], ["Billboard", "빌보드"], ["Binh Dinh", "빈딘"], ["BlackRock", "블랙록"], ["Blackpink", "블랙핑크"], ["Blackrock", "블랙록"],
    ["Blackwell", "블랙웰"], ["Bloomberg", "블룸버그"], ["Bluetooth", "블루투스"], ["Bourgogne", "부르고뉴"], ["ByteDance", "바이트댄스"], ["Bình Định", "빈딘"],
    ["Bắc Giang", "박장"], ["CROSSWORD", "크로스워드"], ["Cambridge", "케임브리지"], ["Cavendish", "캐번디시"], ["Celltrion", "셀트리온"], ["Chainlink", "체인링크"],
    ["Challenge", "챌린지"], ["Changchun", "창춘"], ["Changpeng", "창펑"], ["Chongqing", "충칭"], ["Citigroup", "씨티그룹"], ["Coca-Cola", "코카콜라"],
    ["CoreWeave", "코어위브"], ["Danantara", "다난타라"], ["Dien Bien", "디엔비엔"], ["Dong Thap", "동탑"], ["Economist", "이코노미스트"], ["Eurogroup", "유로그룹"],
    ["Fairtrade", "페어트레이드"], ["FuriosaAI", "퓨리오사에이아이"], ["GLOBALGAP", "글로벌갭"], ["Gelsinger", "겔싱어"], ["Georgieva", "게오르기에바"], ["GlobalGAP", "글로벌갭"],
    ["Greenland", "그린란드"], ["Guangdong", "광둥"], ["Guangzhou", "광저우"], ["Guayaquil", "과야킬"], ["Hai Duong", "하이즈엉"], ["Hai Phong", "하이퐁"],
    ["Hang Seng", "항셍"], ["Hau Giang", "허우장"], ["Hezbollah", "헤즈볼라"], ["Hong Kong", "홍콩"], ["Hyderabad", "하이데라바드"], ["Hải Dương", "하이즈엉"],
    ["Hải Phòng", "하이퐁"], ["Hậu Giang", "허우장"], ["INDOPACOM", "인도페이콤"], ["Indonesia", "인도네시아"], ["Instacart", "인스타카트"], ["Instagram", "인스타그램"],
    ["Interview", "인터뷰"], ["Iron Dome", "아이언돔"], ["Jerusalem", "예루살렘"], ["K-content", "케이콘텐츠"], ["K-culture", "케이컬처"], ["KOSDAQ150", "코스닥백오십"],
    ["Kagoshima", "가고시마"], ["Kaohsiung", "가오슝"], ["Karnataka", "카르나타카"], ["Kasetsart", "까셋삿"], ["Kellanova", "켈라노바"], ["Khanh Hoa", "카인호아"],
    ["Khon Kaen", "콘깬"], ["Khánh Hoà", "카인호아"], ["Khánh Hòa", "카인호아"], ["Limagrain", "리마그레인"], ["Liverpool", "리버풀"], ["Lululemon", "룰루레몬"],
    ["Marseille", "마르세유"], ["Masayoshi", "마사요시"], ["Michoacan", "미초아칸"], ["Michoacán", "미초아칸"], ["Microsoft", "마이크로소프트"], ["Monterrey", "몬테레이"],
    ["NASDAQ100", "나스닥백"], ["NIKKEI225", "닛케이이백이십오"], ["Nasdaq100", "나스닥백"], ["Netanyahu", "네타냐후"], ["Neuralink", "뉴럴링크"], ["New Delhi", "뉴델리"],
    ["New Glenn", "뉴글렌"], ["New START", "뉴스타트"], ["Nha Trang", "냐짱"], ["Nikkei225", "닛케이이백이십오"], ["Ninh Binh", "닌빈"], ["Ninh Bình", "닌빈"],
    ["Normandie", "노르망디"], ["Novonesis", "노보네시스"], ["Novozymes", "노보자임스"], ["Obamacare", "오바마케어"], ["Palembang", "팔렘방"], ["Panasonic", "파나소닉"],
    ["Paramount", "파라마운트"], ["Paranagua", "파라나과"], ["Paranaguá", "파라나과"], ["Pertamina", "페르타미나"], ["Pinduoduo", "핀둬둬"], ["Pinterest", "핀터레스트"],
    ["Pivot Bio", "피벗바이오"], ["Princeton", "프린스턴"], ["Pyongyang", "평양"], ["Quang Nam", "꽝남"], ["Quang Tri", "꽝찌"], ["Quảng Nam", "꽝남"],
    ["Quảng Trị", "꽝찌"], ["Rajasthan", "라자스탄"], ["Ramaphosa", "라마포사"], ["Ramaswamy", "라마스와미"], ["Robinhood", "로빈후드"], ["Roscosmos", "로스코스모스"],
    ["SEVENTEEN", "세븐틴"], ["Sao Paulo", "상파울루"], ["Sheinbaum", "셰인바움"], ["Singapore", "싱가포르"], ["Snowflake", "스노플레이크"], ["Soc Trang", "속짱"],
    ["Starbucks", "스타벅스"], ["Sutskever", "수츠케버"], ["Synaptics", "시냅틱스"], ["São Paulo", "상파울루"], ["Sóc Trăng", "속짱"], ["Telangana", "텔랑가나"],
    ["Thai Binh", "타이빈"], ["Thanh Hoa", "타인호아"], ["Thanh Hoá", "타인호아"], ["Thanh Hóa", "타인호아"], ["Thái Bình", "타이빈"], ["Tocantins", "토칸칭스"],
    ["Tottenham", "토트넘"], ["Venezuela", "베네수엘라"], ["Vinh Long", "빈롱"], ["Vinh Phuc", "빈푹"], ["VnExpress", "브이엔익스프레스"], ["Vĩnh Long", "빈롱"],
    ["Vĩnh Phúc", "빈푹"], ["Wikipedia", "위키피디아"], ["Wimbledon", "윔블던"], ["Worldcoin", "월드코인"], ["Zelenskyy", "젤렌스키"], ["Zhengzhou", "정저우"],
    ["Điện Biên", "디엔비엔"], ["Đồng Tháp", "동탑"], ["เชียงใหม่", "치앙마이"], ["Abhiyaan", "아비얀"], ["Afrikelp", "아프리켈프"], ["AgriFood", "애그리푸드"],
    ["AgriTech", "애그리테크"], ["Agritech", "애그리테크"], ["Agrotech", "애그로테크"], ["Airlines", "에어라인스"], ["Al-Qaeda", "알카에다"], ["Albanese", "앨버니지"],
    ["An Giang", "안장"], ["Bac Lieu", "박리에우"], ["Bac Ninh", "박닌"], ["Bacillus", "바실러스"], ["Barclays", "바클레이스"], ["Barron's", "배런스"],
    ["Bengkulu", "븡쿨루"], ["Bessemer", "베세머"], ["BioPrime", "바이오프라임"], ["Bioworks", "바이오웍스"], ["Bordeaux", "보르도"], ["Brasilia", "브라질리아"],
    ["Brasília", "브라질리아"], ["Bretagne", "브르타뉴"], ["Brittany", "브르타뉴"], ["Broadcom", "브로드컴"], ["Brussels", "브뤼셀"], ["Burgundy", "부르고뉴"],
    ["Bạc Liêu", "박리에우"], ["Bắc Ninh", "박닌"], ["Cambodia", "캄보디아"], ["Cao Bang", "까오방"], ["Cao Bằng", "까오방"], ["Cerebras", "세레브라스"],
    ["Changhua", "장화"], ["Changsha", "창사"], ["Coinbase", "코인베이스"], ["Colorado", "콜로라도"], ["Columbia", "컬럼비아"], ["Covid-19", "코비드 일구"],
    ["Curitiba", "쿠리치바"], ["Dak Nong", "닥농"], ["DeSantis", "디샌티스"], ["DeepMind", "딥마인드"], ["DeepSeek", "딥시크"], ["Deepmind", "딥마인드"],
    ["Deepseek", "딥시크"], ["Deloitte", "딜로이트"], ["Deutsche", "도이체"], ["Dogecoin", "도지코인"], ["Dong Nai", "동나이"], ["Dongguan", "둥관"],
    ["DoorDash", "도어대시"], ["Ericsson", "에릭슨"], ["Ethereum", "이더리움"], ["EuroChem", "유로켐"], ["Euronext", "유로넥스트"], ["Eurostat", "유로스타트"],
    ["Eurozone", "유로존"], ["Facebook", "페이스북"], ["Fidelity", "피델리티"], ["FireWire", "파이어와이어"], ["Fonterra", "폰테라"], ["FoodTech", "푸드테크"],
    ["Foodtech", "푸드테크"], ["Glencore", "글렌코어"], ["Goolsbee", "굴스비"], ["Gopinath", "고피나스"], ["Guardian", "가디언"], ["Guterres", "구테흐스"],
    ["Ha Giang", "하장"], ["Haiphong", "하이퐁"], ["Hangzhou", "항저우"], ["Hassabis", "허사비스"], ["Hathaway", "해서웨이"], ["Hoa Binh", "호아빈"],
    ["Hokkaido", "홋카이도"], ["Holdings", "홀딩스"], ["Holstein", "홀스타인"], ["Hoà Bình", "호아빈"], ["Hung Yen", "흥옌"], ["Hà Giang", "하장"],
    ["Hòa Bình", "호아빈"], ["Hưng Yên", "흥옌"], ["IBOVESPA", "보베스파"], ["ICAR-KVK", "아이씨에이알 케이브이케이"], ["INTERPOL", "인터폴"], ["Interpol", "인터폴"],
    ["JPMorgan", "제이피모건"], ["Jen-Hsun", "젠슨"], ["K-beauty", "케이뷰티"], ["KOSPI200", "코스피이백"], ["Kanazawa", "가나자와"], ["Kashkari", "카시카리"],
    ["Keytruda", "키트루다"], ["Khamenei", "하메네이"], ["King Gnu", "킹 누"], ["Kiyosaki", "기요사키"], ["Kuaishou", "콰이쇼우"], ["Kumamoto", "구마모토"],
    ["Lactalis", "락탈리스"], ["Lai Chau", "라이쩌우"], ["Lai Châu", "라이쩌우"], ["Lam Dong", "럼동"], ["Lang Son", "랑선"], ["Le Monde", "르몽드"],
    ["Li Qiang", "리창"], ["Liaoning", "랴오닝"], ["LinkedIn", "링크드인"], ["Litecoin", "라이트코인"], ["Lockheed", "록히드"], ["Lâm Đồng", "럼동"],
    ["Lạng Sơn", "랑선"], ["MERCOSUR", "메르코수르"], ["Mahindra", "마힌드라"], ["Mainichi", "마이니치"], ["Makassar", "마카사르"], ["Malaysia", "말레이시아"],
    ["Maranhao", "마라냥"], ["Maranhão", "마라냥"], ["McDonald", "맥도날드"], ["McKinsey", "맥킨지"], ["Medellin", "메데인"], ["Medellín", "메데인"],
    ["Medicaid", "메디케이드"], ["Medicare", "메디케어"], ["Medvedev", "메드베데프"], ["Mercedes", "메르세데스"], ["Mercosur", "메르코수르"], ["Mianyang", "몐양"],
    ["Michelin", "미쉐린"], ["Mondelez", "몬델리즈"], ["Monsanto", "몬산토"], ["Moonshot", "문샷"], ["Mounjaro", "마운자로"], ["Nakamoto", "나카모토"],
    ["Nam Dinh", "남딘"], ["Nam Định", "남딘"], ["Neocloud", "네오클라우드"], ["Net-Zero", "넷제로"], ["New York", "뉴욕"], ["NewJeans", "뉴진스"],
    ["Newsweek", "뉴스위크"], ["Nintendo", "닌텐도"], ["Normandy", "노르망디"], ["Northrop", "노스롭"], ["Novartis", "노바티스"], ["Olympics", "올림픽"],
    ["Oreshnik", "오레시니크"], ["PM-KISAN", "피엠키산"], ["PM-Kisan", "피엠키산"], ["Pakistan", "파키스탄"], ["Palantir", "팔란티어"], ["Paradeep", "파라딥"],
    ["Paxlovid", "팍스로비드"], ["Pentagon", "펜타곤"], ["Pershing", "퍼싱"], ["Petronas", "페트로나스"], ["PhosAgro", "포스아그로"], ["Phu Quoc", "푸꾸옥"],
    ["Phú Quốc", "푸꾸옥"], ["Pingtung", "핑둥"], ["Polestar", "폴스타"], ["Politico", "폴리티코"], ["Polkadot", "폴카닷"], ["Provence", "프로방스"],
    ["Qualcomm", "퀄컴"], ["Raytheon", "레이시온"], ["Reliance", "릴라이언스"], ["Robotaxi", "로보택시"], ["Rondonia", "혼도니아"], ["Rondônia", "혼도니아"],
    ["Roullier", "룰리에"], ["SKUAST-K", "스쿠아스트 케이"], ["SYNGENTA", "신젠타"], ["Santiago", "산티아고"], ["Sarandos", "서랜도스"], ["Scotland", "스코틀랜드"],
    ["Seedance", "시댄스"], ["Semarang", "스마랑"], ["Shandong", "산둥"], ["Shanghai", "상하이"], ["Shenyang", "선양"], ["Shenzhen", "선전"],
    ["Shenzhou", "선저우"], ["Shizuoka", "시즈오카"], ["Snapchat", "스냅챗"], ["SoftBank", "소프트뱅크"], ["Softbank", "소프트뱅크"], ["Solidigm", "솔리다임"],
    ["Stanford", "스탠퍼드"], ["Starlink", "스타링크"], ["Starship", "스타십"], ["Subianto", "수비안토"], ["Sulawesi", "술라웨시"], ["Suleyman", "술레이만"],
    ["Sumatera", "수마트라"], ["Surabaya", "수라바야"], ["Syngenta", "신젠타"], ["Taichung", "타이중"], ["Takaichi", "다카이치"], ["Tay Ninh", "떠이닌"],
    ["Telegram", "텔레그램"], ["Thailand", "태국"], ["Tiangong", "톈궁"], ["Tomahawk", "토마호크"], ["Toulouse", "툴루즈"], ["Tra Vinh", "짜빈"],
    ["Trà Vinh", "짜빈"], ["Tuoi Tre", "뚜오이째"], ["Tây Ninh", "떠이닌"], ["Unilever", "유니레버"], ["Uralkali", "우랄칼리"], ["VN-Index", "브이엔지수"],
    ["Valencia", "발렌시아"], ["Vanguard", "뱅가드"], ["Ventures", "벤처스"], ["Viet Nam", "베트남"], ["Vung Tau", "붕따우"], ["Vũng Tàu", "붕따우"],
    ["WhatsApp", "왓츠앱"], ["Xinjiang", "신장"], ["Yangzhou", "양저우"], ["Zaragoza", "사라고사"], ["Zelensky", "젤렌스키"], ["Zepbound", "젭바운드"],
    ["Zhejiang", "저장"], ["net-zero", "넷제로"], ["Đắk Nông", "닥농"], ["Đồng Nai", "동나이"], ["สุรินทร์", "수린"], ["เชียงราย", "치앙라이"],
    ["AFRICOM", "아프리콤"], ["APR1400", "에이피알천사백"], ["ARIRANG", "아리랑"], ["Abhiyan", "아비얀"], ["Acadian", "아카디안"], ["AirPods", "에어팟"],
    ["Alibaba", "알리바바"], ["Allianz", "알리안츠"], ["Almeria", "알메리아"], ["Almería", "알메리아"], ["AlphaGo", "알파고"], ["America", "아메리카"],
    ["Android", "안드로이드"], ["Applied", "어플라이드"], ["Arabica", "아라비카"], ["Arnault", "아르노"], ["Arsenal", "아스널"], ["Artemis", "아르테미스"],
    ["Bac Kan", "박깐"], ["Bandung", "반둥"], ["Bangkok", "방콕"], ["Baoying", "바오잉"], ["Beijing", "베이징"], ["Ben Tre", "벤째"],
    ["Benioff", "베니오프"], ["Bessent", "베선트"], ["Binance", "바이낸스"], ["Biobest", "바이오베스트"], ["Biochar", "바이오차"], ["Bitcoin", "비트코인"],
    ["Bithumb", "빗썸"], ["Bovespa", "보베스파"], ["Britain", "영국"], ["Buffett", "버핏"], ["Bắc Kạn", "박깐"], ["Bến Tre", "벤째"],
    ["CARICOM", "카리콤"], ["CENTCOM", "센트콤"], ["Can Tho", "껀터"], ["Capital", "캐피털"], ["Cardano", "카르다노"], ["Cargill", "카길"],
    ["Carlyle", "칼라일"], ["Cartier", "까르띠에"], ["Case IH", "케이스 아이에이치"], ["Chambal", "참발"], ["Chelsea", "첼시"], ["Chengdu", "청두"],
    ["Chennai", "첸나이"], ["Chevron", "셰브론"], ["ChiNext", "차이넥스트"], ["Chouhan", "차우한"], ["Citadel", "시타델"], ["Coinone", "코인원"],
    ["Comcast", "컴캐스트"], ["Copilot", "코파일럿"], ["Cordoba", "코르도바"], ["Corteva", "코르테바"], ["Coupang", "쿠팡"], ["Córdoba", "코르도바"],
    ["Cần Thơ", "껀터"], ["Da Nang", "다낭"], ["Daimler", "다임러"], ["Dak Lak", "닥락"], ["Deckers", "데커스"], ["Discord", "디스코드"],
    ["Disney+", "디즈니플러스"], ["Dodgers", "다저스"], ["Donbass", "돈바스"], ["Dropbox", "드롭박스"], ["ENHYPEN", "엔하이픈"], ["EURATOM", "유라톰"],
    ["EUROPOL", "유로폴"], ["El Nino", "엘니뇨"], ["El Niño", "엘니뇨"], ["Ellison", "엘리슨"], ["Embraer", "엠브라에르"], ["Embrapa", "엠브라파"],
    ["England", "잉글랜드"], ["Epstein", "엡스타인"], ["Erdogan", "에르도안"], ["Erdoğan", "에르도안"], ["Europol", "유로폴"], ["Ferrari", "페라리"],
    ["Fortune", "포천"], ["Foxconn", "폭스콘"], ["Freddie", "프레디"], ["Frontex", "프론텍스"], ["Furiosa", "퓨리오사"], ["GLONASS", "글로나스"],
    ["Gabbard", "개버드"], ["Gartner", "가트너"], ["Gazprom", "가스프롬"], ["General", "제너럴"], ["Genesis", "제네시스"], ["Germany", "독일"],
    ["Gia Lai", "잘라이"], ["Goldman", "골드만"], ["Grammys", "그래미"], ["Grumman", "그러먼"], ["Guangxi", "광시"], ["Guizhou", "구이저우"],
    ["Gujarat", "구자라트"], ["Ha Tinh", "하띤"], ["Hankook", "한국"], ["Harvard", "하버드"], ["Haryana", "하리아나"], ["Hassett", "해싯"],
    ["Hegseth", "헤그세스"], ["Hershey", "허쉬"], ["Hitachi", "히타치"], ["Houthis", "후티"], ["Hualien", "화롄"], ["Hugging", "허깅"],
    ["Hwasong", "화성"], ["Hyundai", "현대"], ["Hà Tĩnh", "하띤"], ["ICRISAT", "이크리샛"], ["Iberico", "이베리코"], ["Infosys", "인포시스"],
    ["Invesco", "인베스코"], ["Jakarta", "자카르타"], ["Jalisco", "할리스코"], ["Javelin", "재블린"], ["Jiangsu", "장쑤"], ["Jiangxi", "장시"],
    ["K-drama", "케이드라마"], ["KATSEYE", "캣츠아이"], ["Kadyrov", "카디로프"], ["Kellogg", "켈로그"], ["Kennedy", "케네디"], ["Kinzhal", "킨잘"],
    ["Kishida", "기시다"], ["Kolkata", "콜카타"], ["Komatsu", "고마쓰"], ["Kon Tum", "꼰뚬"], ["Koppert", "코퍼트"], ["Kremlin", "크렘린"],
    ["Krugman", "크루그먼"], ["Kunming", "쿤밍"], ["LPDDR5X", "엘피디디알파이브엑스"], ["La Nina", "라니냐"], ["La Niña", "라니냐"], ["Lagarde", "라가르드"],
    ["Lampung", "람풍"], ["Lao Cai", "라오까이"], ["Leavitt", "레빗"], ["Leqembi", "레켐비"], ["Long An", "롱안"], ["Lutnick", "러트닉"],
    ["Lào Cai", "라오까이"], ["MANPADS", "맨패즈"], ["Ma'aden", "마덴"], ["MacBook", "맥북"], ["Machado", "마차도"], ["Mamdani", "맘다니"],
    ["Marvell", "마벨"], ["Masters", "마스터스"], ["Meituan", "메이퇀"], ["Merauke", "메라우케"], ["MetLife", "메트라이프"], ["MiniMax", "미니맥스"],
    ["Mistral", "미스트랄"], ["Moderna", "모더나"], ["Moody's", "무디스"], ["Mustafa", "무스타파"], ["Myanmar", "미얀마"], ["Mê Kông", "메콩"],
    ["Nadella", "나델라"], ["Nanjing", "난징"], ["Nanning", "난닝"], ["Navalny", "나발니"], ["Navarro", "나바로"], ["NetZero", "넷제로"],
    ["Netflix", "넷플릭스"], ["Nghe An", "응에안"], ["Nghệ An", "응에안"], ["Nigeria", "나이지리아"], ["Niigata", "니가타"], ["Ningxia", "닝샤"],
    ["Non-GMO", "논 지엠오"], ["Nordisk", "노디스크"], ["NuScale", "뉴스케일"], ["Nutrien", "뉴트리엔"], ["Omicron", "오미크론"], ["Optimus", "옵티머스"],
    ["Ozempic", "오젬픽"], ["Patriot", "패트리엇"], ["Pattaya", "파타야"], ["PepsiCo", "펩시코"], ["Philips", "필립스"], ["Phu Tho", "푸토"],
    ["Phu Yen", "푸옌"], ["Phú Thọ", "푸토"], ["Phú Yên", "푸옌"], ["Polygon", "폴리곤"], ["Pony.ai", "포니에이아이"], ["Porsche", "포르쉐"],
    ["Prabowo", "프라보워"], ["Qingdao", "칭다오"], ["Qinghai", "칭하이"], ["Rakuten", "라쿠텐"], ["Rapidus", "라피더스"], ["Renault", "르노"],
    ["Reuters", "로이터"], ["Revolut", "레볼루트"], ["Robusta", "로부스타"], ["Ronaldo", "호날두"], ["Rosario", "로사리오"], ["Rosatom", "로사톰"],
    ["Rosneft", "로스네프트"], ["Roubini", "루비니"], ["Roundup", "라운드업"], ["Samsung", "삼성"], ["SanDisk", "샌디스크"], ["Sandisk", "샌디스크"],
    ["Sankalp", "산칼프"], ["Schmidt", "슈미트"], ["Schumer", "슈머"], ["Semafor", "세마포"], ["Sephora", "세포라"], ["Sequoia", "세쿼이아"],
    ["Serie A", "세리에 아"], ["Sevilla", "세비야"], ["Seville", "세비야"], ["Shaanxi", "산시"], ["Shivraj", "시브라지"], ["Shopify", "쇼피파이"],
    ["Sichuan", "쓰촨"], ["Siemens", "지멘스"], ["Sinaloa", "시날로아"], ["Spotify", "스포티파이"], ["Sputnik", "스푸트니크"], ["Starmer", "스타머"],
    ["Sumatra", "수마트라"], ["Summers", "서머스"], ["Sài Gòn", "사이공"], ["TP. HCM", "호찌민"], ["Taitung", "타이둥"], ["Taliban", "탈레반"],
    ["Tamiflu", "타미플루"], ["Tan Tra", "떤짜"], ["Tencent", "텐센트"], ["ThaiGAP", "타이갭"], ["Tianjin", "톈진"], ["Tiffany", "티파니"],
    ["Toshiba", "도시바"], ["Trudeau", "트뤼도"], ["Tsugaru", "쓰가루"], ["Tsukuba", "쓰쿠바"], ["Tân Trà", "떤짜"], ["Türkiye", "튀르키예"],
    ["US Open", "유에스오픈"], ["Ukraine", "우크라이나"], ["Unitree", "유니트리"], ["Upstage", "업스테이지"], ["VNINDEX", "브이엔지수"], ["Valagro", "발라그로"],
    ["Variety", "버라이어티"], ["VietGAP", "비엣갭"], ["Vietnam", "베트남"], ["VinFast", "빈패스트"], ["Viterra", "비테라"], ["Vuitton", "비통"],
    ["Walmart", "월마트"], ["Wang Yi", "왕이"], ["Weather", "웨더"], ["Windows", "윈도"], ["Witkoff", "위트코프"], ["Workday", "워크데이"],
    ["Wozniak", "워즈니악"], ["Yangtze", "창장강"], ["Yankees", "양키스"], ["Yen Bai", "옌바이"], ["Yomiuri", "요미우리"], ["YouTube", "유튜브"],
    ["Youtube", "유튜브"], ["Yên Bái", "옌바이"], ["arabica", "아라비카"], ["biochar", "바이오차"], ["bitcoin", "비트코인"], ["iShares", "아이셰어즈"],
    ["non-GMO", "논 지엠오"], ["robusta", "로부스타"], ["Đà Nẵng", "다낭"], ["Đắk Lắc", "닥락"], ["Đắk Lắk", "닥락"], ["กรุงเทพ", "방콕"],
    ["ขอนแก่น", "콘깬"], ["ATACMS", "에이태큼스"], ["Abbott", "애보트"], ["Ackman", "애크먼"], ["Adidas", "아디다스"], ["Africa", "아프리카"],
    ["AgTech", "애그테크"], ["AgriSA", "애그리에스에이"], ["Agtech", "애그테크"], ["Airbnb", "에어비앤비"], ["Airbus", "에어버스"], ["Altman", "올트먼"],
    ["Amazon", "아마존"], ["Amodei", "아모데이"], ["Anutin", "아누틴"], ["Apollo", "아폴로"], ["Aramco", "아람코"], ["BRANDT", "브랜트"],
    ["Ba Ria", "바리어"], ["Bayern", "바이에른"], ["Berlin", "베를린"], ["Boeing", "보잉"], ["Bogota", "보고타"], ["Bogotá", "보고타"],
    ["Bostic", "보스틱"], ["Bowman", "보먼"], ["Brazil", "브라질"], ["Brexit", "브렉시트"], ["Bà Rịa", "바리어"], ["C.Vale", "세발레"],
    ["CIMMYT", "심밋"], ["CITICS", "시틱스"], ["CRISPR", "크리스퍼"], ["Ca Mau", "까마우"], ["Caixin", "차이신"], ["Canada", "캐나다"],
    ["Cannes", "칸"], ["Carney", "카니"], ["Cathie", "캐시"], ["Chanel", "샤넬"], ["Chiayi", "자이"], ["Circle", "서클"],
    ["Claude", "클로드"], ["Costco", "코스트코"], ["Cramer", "크레이머"], ["Crimea", "크림반도"], ["Cursor", "커서"], ["Cà Mau", "까마우"],
    ["D-Wave", "디웨이브"], ["DALL-E", "달리"], ["DEFCON", "데프콘"], ["Da Lat", "달랏"], ["Dalian", "다롄"], ["Danang", "다낭"],
    ["Danone", "다논"], ["Darfur", "다르푸르"], ["Disney", "디즈니"], ["Donald", "도널드"], ["Donbas", "돈바스"], ["Doosan", "두산"],
    ["Dorsey", "도시"], ["DuPont", "듀폰"], ["EBITDA", "에비타"], ["ECOWAS", "에코와스"], ["EXAONE", "엑사원"], ["Eagles", "이글스"],
    ["Europe", "유럽"], ["Evonik", "에보닉"], ["Exaone", "엑사원"], ["Exynos", "엑시노스"], ["Falcon", "팰컨"], ["Fannie", "패니"],
    ["Farage", "패라지"], ["Forbes", "포브스"], ["Foshan", "포산"], ["France", "프랑스"], ["Fujian", "푸젠"], ["Fulvic", "풀빅"],
    ["Fuzhou", "푸저우"], ["GPT-4o", "지피티포오"], ["GSOMIA", "지소미아"], ["Galaxy", "갤럭시"], ["Gallup", "갤럽"], ["Gemini", "제미나이"],
    ["Geneva", "제네바"], ["Giants", "자이언츠"], ["Gilead", "길리어드"], ["GitHub", "깃허브"], ["Google", "구글"], ["Grammy", "그래미"],
    ["Grossi", "그로시"], ["Guilin", "구이린"], ["HANARO", "하나로"], ["HIMARS", "하이마스"], ["Ha Nam", "하남"], ["Ha Noi", "하노이"],
    ["Hainan", "하이난"], ["Hanwha", "한화"], ["Hanwoo", "한우"], ["Harbin", "하얼빈"], ["Harris", "해리스"], ["Hermes", "에르메스"],
    ["Hermès", "에르메스"], ["Hinton", "힌턴"], ["Hopper", "호퍼"], ["Houthi", "후티"], ["Huawei", "화웨이"], ["Hubble", "허블"],
    ["Hà Nam", "하남"], ["Hà Nội", "하노이"], ["Ishiba", "이시바"], ["Israel", "이스라엘"], ["Jaguar", "재규어"], ["Jensen", "젠슨"],
    ["Jerome", "제롬"], ["Jokowi", "조코위"], ["K-FOOD", "케이푸드"], ["K-Food", "케이푸드"], ["K-food", "케이푸드"], ["KG모빌리티", "케이지모빌리티"],
    ["KRX300", "케이알엑스삼백"], ["KUBOTA", "구보타"], ["Kagawa", "가가와"], ["Kanana", "카나나"], ["Kelpak", "켈팍"], ["Kerala", "케랄라"],
    ["Kharif", "카리프"], ["Kioxia", "키옥시아"], ["Klarna", "클라르나"], ["Korbit", "코빗"], ["Kraken", "크라켄"], ["Krishi", "크리시"],
    ["Kubota", "구보타"], ["Kugler", "쿠글러"], ["Kuiper", "카이퍼"], ["Kuroda", "구로다"], ["LGBTQ+", "엘지비티큐플러스"], ["LPDDR5", "엘피디디알파이브"],
    ["LPDDR6", "엘피디디알식스"], ["LaLiga", "라리가"], ["Labubu", "라부부"], ["Lavrov", "라브로프"], ["Le Pen", "르펜"], ["LeBron", "르브론"],
    ["Lenovo", "레노버"], ["London", "런던"], ["Luckin", "루이싱"], ["Maaden", "마덴"], ["Macron", "마크롱"], ["Maduro", "마두로"],
    ["Manila", "마닐라"], ["Marcos", "마르코스"], ["Martin", "마틴"], ["Mekong", "메콩"], ["Meloni", "멜로니"], ["Mexico", "멕시코"],
    ["MiG-29", "미그이십구"], ["Micron", "마이크론"], ["Mizuho", "미즈호"], ["Morgan", "모건"], ["Mosaic", "모자이크"], ["Moscow", "모스크바"],
    ["MotoGP", "모토지피"], ["Motors", "모터스"], ["Moutai", "마오타이"], ["Mumbai", "뭄바이"], ["Murati", "무라티"], ["Murcia", "무르시아"],
    ["México", "멕시코"], ["NASCAR", "나스카"], ["NIKKEI", "닛케이"], ["Nantes", "낭트"], ["Nantou", "난터우"], ["Napoli", "나폴리"],
    ["Nestle", "네슬레"], ["Nestlé", "네슬레"], ["Newsom", "뉴섬"], ["Nguyen", "응우옌"], ["Nguyễn", "응우옌"], ["Nikkei", "닛케이"],
    ["Ningbo", "닝보"], ["Nippon", "닛폰"], ["Nissan", "닛산"], ["Nomura", "노무라"], ["Nscale", "엔스케일"], ["Nufarm", "누팜"],
    ["Nvidia", "엔비디아"], ["Odisha", "오디샤"], ["Ohtani", "오타니"], ["OneWeb", "원웹"], ["Oracle", "오라클"], ["Oscars", "오스카"],
    ["Oxford", "옥스퍼드"], ["Padres", "파드리스"], ["Parana", "파라나"], ["Paraná", "파라나"], ["PayPal", "페이팔"], ["PayPay", "페이페이"],
    ["Pelosi", "펠로시"], ["Peskov", "페스코프"], ["Pfizer", "화이자"], ["Phuket", "푸껫"], ["Pichai", "피차이"], ["Powell", "파월"],
    ["Punjab", "펀자브"], ["RIMPAC", "림팩"], ["Reddit", "레딧"], ["Rennes", "렌"], ["Ripple", "리플"], ["Rivian", "리비안"],
    ["Russia", "러시아"], ["S&P500", "에스앤피오백"], ["SENSEX", "센섹스"], ["SKUAST", "스쿠아스트"], ["Saigon", "사이공"], ["Sakata", "사카타"],
    ["Sanofi", "사노피"], ["Santos", "산투스"], ["Sanxin", "싼신"], ["Sarmat", "사르마트"], ["Saylor", "세일러"], ["Scholz", "숄츠"],
    ["Schwab", "슈왑"], ["Sensex", "센섹스"], ["Shahed", "샤헤드"], ["Shanxi", "산시"], ["Sinwar", "신와르"], ["Solana", "솔라나"],
    ["Son La", "선라"], ["Sonnet", "소네트"], ["Sonora", "소노라"], ["SpaceX", "스페이스엑스"], ["Stripe", "스트라이프"], ["Subaru", "스바루"],
    ["Sundar", "순다르"], ["Suzhou", "쑤저우"], ["Suzuki", "스즈키"], ["Sơn La", "선라"], ["TP HCM", "호찌민"], ["TP.HCM", "호찌민"],
    ["Tainan", "타이난"], ["Taipei", "타이베이"], ["Taiwan", "대만"], ["Target", "타깃"], ["Taurus", "타우러스"], ["Tedros", "테드로스"],
    ["Tehran", "테헤란"], ["Tether", "테더"], ["TikTok", "틱톡"], ["Tiktok", "틱톡"], ["Tinubu", "티누부"], ["To Lam", "또 럼"],
    ["Toyota", "도요타"], ["Turkey", "튀르키예"], ["Tô Lâm", "또 럼"], ["UNAIDS", "유엔에이즈"], ["UNFCCC", "유엔에프씨씨씨"], ["UNIFIL", "유니필"],
    ["Uniqlo", "유니클로"], ["United", "유나이티드"], ["Urumqi", "우루무치"], ["V-NAND", "브이낸드"], ["Viksit", "빅싯"], ["Voices", "보이시스"],
    ["Wagner", "바그너"], ["Waller", "월러"], ["Warner", "워너"], ["Warren", "워런"], ["Weekly", "위클리"], ["Wegovy", "위고비"],
    ["Wilmar", "윌마"], ["Xiamen", "샤먼"], ["Xiaomi", "샤오미"], ["Xinhua", "신화통신"], ["YANMAR", "얀마"], ["Yanmar", "얀마"],
    ["Yellen", "옐런"], ["Yonhap", "연합"], ["YouGov", "유고브"], ["Yunlin", "윈린"], ["Yunnan", "윈난"], ["fulvic", "풀빅"],
    ["iPhone", "아이폰"], ["Đà Lạt", "달랏"], ["ภูเก็ต", "푸껫"], ["อนุทิน", "아누틴"], ["49ers", "포티나이너스"], ["ADAMA", "아다마"],
    ["AIPAC", "에이팩"], ["ANZUS", "앤저스"], ["ATEEZ", "에이티즈"], ["AWACS", "에이왁스"], ["Abbas", "아바스"], ["Acron", "아크론"],
    ["Adobe", "어도비"], ["Alexa", "알렉사"], ["Angus", "앵거스"], ["Anhui", "안후이"], ["Anwar", "안와르"], ["Apple", "애플"],
    ["Asahi", "아사히"], ["Assam", "아삼"], ["Axios", "악시오스"], ["BAYER", "바이엘"], ["Bahia", "바이아"], ["Baidu", "바이두"],
    ["Banga", "방가"], ["Barra", "바라"], ["Bayer", "바이엘"], ["Bezos", "베이조스"], ["Biden", "바이든"], ["Bihar", "비하르"],
    ["Bixby", "빅스비"], ["Bondi", "본디"], ["Bosch", "보쉬"], ["Bunge", "번기"], ["Burry", "버리"], ["Busan", "부산"],
    ["Bybit", "바이비트"], ["CADIZ", "차디즈"], ["CAR-T", "카티"], ["CELAC", "셀락"], ["CF100", "씨에프백"], ["CHIPS", "칩스"],
    ["CLAAS", "클라스"], ["CODEX", "코덱스"], ["COFCO", "코프코"], ["COFIX", "코픽스"], ["COMEX", "코멕스"], ["CONAB", "코나브"],
    ["COP16", "콥십육"], ["COP26", "콥이십육"], ["COP27", "콥이십칠"], ["COP28", "콥이십팔"], ["COP29", "콥이십구"], ["COP30", "콥삼십"],
    ["COP31", "콥삼십일"], ["COP32", "콥삼십이"], ["COVAX", "코백스"], ["Canva", "캔바"], ["Chase", "체이스"], ["Chery", "체리"],
    ["Chiba", "지바"], ["China", "중국"], ["Cisco", "시스코"], ["Claas", "클라스"], ["Codex", "코덱스"], ["Conab", "코나브"],
    ["Covid", "코비드"], ["DARPA", "다르파"], ["DINKs", "딩크"], ["Daiso", "다이소"], ["Dalat", "달랏"], ["Dalio", "달리오"],
    ["Dario", "다리오"], ["Davos", "다보스"], ["DeepX", "딥엑스"], ["Deere", "디어"], ["Delhi", "델리"], ["Demis", "데미스"],
    ["Depot", "디포"], ["Dijon", "디종"], ["Dimon", "다이먼"], ["Dutch", "네덜란드"], ["Ebola", "에볼라"], ["Egypt", "이집트"],
    ["Emart", "이마트"], ["Emmys", "에미"], ["Exxon", "엑손"], ["F-15K", "에프십오케이"], ["F-35A", "에프삼십오에이"], ["FA-50", "에프에이오십"],
    ["FAANG", "팡"], ["Fargo", "파고"], ["Fendt", "펜트"], ["Figma", "피그마"], ["Fitch", "피치"], ["GB200", "지비이백"],
    ["GB300", "지비삼백"], ["GDDR6", "지디디알식스"], ["GDDR7", "지디디알세븐"], ["GLP-1", "지엘피원"], ["GPT-4", "지피티포"], ["GPT-5", "지피티파이브"],
    ["GPT-6", "지피티식스"], ["Gansu", "간쑤"], ["Gates", "게이츠"], ["Geely", "지리"], ["Gemma", "젬마"], ["Gen Z", "젠지"],
    ["GenAI", "젠에이아이"], ["Gmail", "지메일"], ["Goias", "고이아스"], ["Goiás", "고이아스"], ["Gopax", "고팍스"], ["Greer", "그리어"],
    ["Group", "그룹"], ["Gucci", "구찌"], ["HACCP", "해썹"], ["HAMAS", "하마스"], ["HBM3E", "에이치비엠쓰리이"], ["HBM4E", "에이치비엠포이"],
    ["Haier", "하이얼"], ["Haifa", "하이파"], ["Haiku", "하이쿠"], ["Hamas", "하마스"], ["Hanoi", "하노이"], ["Hebei", "허베이"],
    ["Hefei", "허페이"], ["Henan", "허난"], ["Honda", "혼다"], ["Huang", "황"], ["Hubei", "후베이"], ["Humic", "휴믹"],
    ["Hunan", "후난"], ["Hynix", "하이닉스"], ["ICEYE", "아이스아이"], ["IELTS", "아이엘츠"], ["IFFCO", "이프코"], ["ILLIT", "아일릿"],
    ["IRENA", "이레나"], ["India", "인도"], ["Intel", "인텔"], ["Ipsos", "입소스"], ["Isaan", "이산"], ["Italy", "이탈리아"],
    ["JADIZ", "자디즈"], ["Jambi", "잠비"], ["Jamie", "제이미"], ["Japan", "일본"], ["Jassy", "재시"], ["Jilin", "지린"],
    ["Jinan", "지난"], ["Jogja", "욕야카르타"], ["Jones", "존스"], ["K-ETS", "케이 이티에스"], ["K-GAP", "케이갭"], ["K-Pop", "케이팝"],
    ["KADIZ", "카디즈"], ["KAMAZ", "카마즈"], ["KF-16", "케이에프십육"], ["KF-21", "케이에프이십일"], ["KODEX", "코덱스"], ["KOSEF", "코세프"],
    ["KSTAR", "케이스타"], ["Kakao", "카카오"], ["Kenya", "케냐"], ["Kisan", "키산"], ["Kling", "클링"], ["Kochi", "고치"],
    ["Korea", "코리아"], ["Kurly", "컬리"], ["Kursk", "쿠르스크"], ["Kyodo", "교도"], ["Kyoto", "교토"], ["L-SAM", "엘샘"],
    ["LASER", "레이저"], ["LIBOR", "리보"], ["LIDAR", "라이다"], ["Larry", "래리"], ["LeCun", "르쿤"], ["Lexus", "렉서스"],
    ["Lhasa", "라싸"], ["Libor", "리보"], ["Lidar", "라이다"], ["Lille", "릴"], ["Lilly", "릴리"], ["Llama", "라마"],
    ["Lotte", "롯데"], ["Louis", "루이"], ["Lucid", "루시드"], ["M-SAM", "엠샘"], ["MATIF", "마티프"], ["Manus", "마누스"],
    ["Mazda", "마쓰다"], ["Medan", "메단"], ["Merck", "머크"], ["Messi", "메시"], ["Micro", "마이크로"], ["Midea", "메이디"],
    ["Milei", "밀레이"], ["Miran", "마이런"], ["Mixue", "미쉐"], ["NIFTY", "니프티"], ["NK603", "엔케이육공삼"], ["NORAD", "노라드"],
    ["NYMEX", "나이멕스"], ["Naver", "네이버"], ["Nifty", "니프티"], ["Nokia", "노키아"], ["Oatly", "오틀리"], ["Obama", "오바마"],
    ["Orban", "오르반"], ["Orbán", "오르반"], ["Osaka", "오사카"], ["Oscar", "오스카"], ["PAC-2", "팩투"], ["PAC-3", "팩쓰리"],
    ["PM2.5", "피엠이쩜오"], ["Papua", "파푸아"], ["Paris", "파리"], ["Patel", "파텔"], ["Pepsi", "펩시"], ["Piaui", "피아우이"],
    ["Piauí", "피아우이"], ["Posco", "포스코"], ["Prada", "프라다"], ["Pupuk", "푸푹"], ["Putin", "푸틴"], ["QAFCO", "카프코"],
    ["Qatar", "카타르"], ["Quito", "키토"], ["RADAR", "레이더"], ["RE100", "알이백"], ["REDD+", "레드플러스"], ["Radar", "레이더"],
    ["Reims", "랭스"], ["Roche", "로슈"], ["Rolex", "롤렉스"], ["Rubin", "루빈"], ["Rubio", "루비오"], ["Rutte", "뤼터"],
    ["S-400", "에스사백"], ["SAARC", "사크"], ["SABIC", "사빅"], ["SIPRI", "시프리"], ["SONAR", "소나"], ["START", "스타트"],
    ["STOXX", "스톡스"], ["Sachs", "삭스"], ["Satya", "사티아"], ["Saudi", "사우디"], ["Seoul", "서울"], ["Shein", "쉬인"],
    ["Shell", "셸"], ["Slack", "슬랙"], ["Soros", "소로스"], ["Spain", "스페인"], ["Steel", "스틸"], ["Steve", "스티브"],
    ["Stoxx", "스톡스"], ["Sudan", "수단"], ["Super", "슈퍼"], ["Surin", "수린"], ["TIGER", "타이거"], ["TIMAC", "티막"],
    ["TOEFL", "토플"], ["TOEIC", "토익"], ["TOPIX", "토픽스"], ["TPHCM", "호찌민"], ["TWICE", "트와이스"], ["Takii", "다키이"],
    ["Terra", "테라"], ["Tesla", "테슬라"], ["Texas", "텍사스"], ["Thiel", "틸"], ["Tibet", "티베트"], ["Tinto", "틴토"],
    ["Tokio", "도쿄"], ["Tokyo", "도쿄"], ["Topix", "토픽스"], ["Trump", "트럼프"], ["Tyson", "타이슨"], ["UAN28", "유에이엔 이십팔"],
    ["UAN30", "유에이엔 삼십"], ["UAN32", "유에이엔 삼십이"], ["UNIDO", "유니도"], ["UPCoM", "업콤"], ["USB-C", "유에스비씨"], ["Upbit", "업비트"],
    ["VNeID", "브이엔이아이디"], ["Vance", "밴스"], ["Volvo", "볼보"], ["WASDE", "와스디"], ["Wagyu", "와규"], ["Warsh", "워시"],
    ["Waymo", "웨이모"], ["Wells", "웰스"], ["Wuhan", "우한"], ["XPeng", "샤오펑"], ["Xi'an", "시안"], ["Xpeng", "샤오펑"],
    ["YIMBY", "임비"], ["Yahoo", "야후"], ["Zeekr", "지커"], ["aespa", "에스파"], ["eVTOL", "이브이톨"], ["humic", "휴믹"],
    ["hynix", "하이닉스"], ["i-SMR", "아이에스엠알"], ["macOS", "맥오에스"], ["พัทยา", "파타야"], ["A100", "에이백"], ["A220", "에이이이공"],
    ["A320", "에이삼이공"], ["A321", "에이삼이일"], ["A330", "에이삼삼공"], ["A350", "에이삼오공"], ["A380", "에이삼팔공"], ["ADIZ", "아디즈"],
    ["AESA", "에이사"], ["AGCO", "아그코"], ["AGRA", "아그라"], ["AGRI", "아그리"], ["AGRO", "아그로"], ["AIoT", "에이아이오티"],
    ["AMEX", "아멕스"], ["ASEM", "아셈"], ["ASIC", "에이식"], ["Aceh", "아체"], ["Agro", "아그로"], ["AmEx", "아멕스"],
    ["Amex", "아멕스"], ["Arla", "알라"], ["Asia", "아시아"], ["B-1B", "비원비"], ["B-52", "비오십이"], ["B200", "비이백"],
    ["B300", "비삼백"], ["BASF", "바스프"], ["Bali", "발리"], ["Bank", "뱅크"], ["Benz", "벤츠"], ["Bild", "빌트"],
    ["Bill", "빌"], ["Bose", "보스"], ["Brin", "브린"], ["CBAM", "씨밤"], ["CBOT", "시봇"], ["COAT", "코트"],
    ["CUDA", "쿠다"], ["Cali", "칼리"], ["Citi", "씨티"], ["Cook", "쿡"], ["Corp", "코프"], ["D.C.", "디씨"],
    ["DART", "다트"], ["DDR4", "디디알포"], ["DDR5", "디디알파이브"], ["DINK", "딩크"], ["DOGE", "도지"], ["DeFi", "디파이"],
    ["Defi", "디파이"], ["Dell", "델"], ["Doge", "도지"], ["EBay", "이베이"], ["EFTA", "에프타"], ["ENSO", "엔소"],
    ["Elon", "일론"], ["Emmy", "에미"], ["Eric", "에릭"], ["F-16", "에프십육"], ["F-22", "에프이십이"], ["F-35", "에프삼십오"],
    ["FANG", "팡"], ["FEMA", "피마"], ["FIBA", "피바"], ["FIRE", "파이어"], ["FLUX", "플럭스"], ["FTSE", "풋시"],
    ["Face", "페이스"], ["Fink", "핑크"], ["Ford", "포드"], ["Fund", "펀드"], ["GMAT", "지맷"], ["GOAT", "고트"],
    ["Gaza", "가자"], ["GenZ", "젠지"], ["Grab", "그랩"], ["Grok", "그록"], ["H100", "에이치백"], ["H1N1", "에이치일엔일"],
    ["H200", "에이치이백"], ["H3N2", "에이치삼엔이"], ["H5N1", "에이치오엔일"], ["H5N6", "에이치오엔육"], ["H5N8", "에이치오엔팔"], ["H7N9", "에이치칠엔구"],
    ["H9N2", "에이치구엔이"], ["HBM3", "에이치비엠쓰리"], ["HBM4", "에이치비엠포"], ["HCMC", "호찌민"], ["Hang", "항"], ["Home", "홈"],
    ["Huma", "휴마"], ["ICAO", "이카오"], ["ISIS", "아이시스"], ["ITER", "이터"], ["Iger", "아이거"], ["Ikea", "이케아"],
    ["IonQ", "아이온큐"], ["Iran", "이란"], ["JAXA", "작사"], ["JDAM", "제이댐"], ["JGAP", "제이갭"], ["Jack", "잭"],
    ["Jeff", "제프"], ["Jobs", "잡스"], ["KASA", "카사"], ["KG그룹", "케이지그룹"], ["KG스틸", "케이지스틸"], ["KIKO", "키코"],
    ["KOSA", "코사"], ["KOVO", "코보"], ["Kiev", "키이우"], ["Kimi", "키미"], ["Kobe", "고베"], ["Koch", "코크"],
    ["Kyiv", "키이우"], ["LIFE", "라이프"], ["LUNA", "루나"], ["Laos", "라오스"], ["Lego", "레고"], ["Lima", "리마"],
    ["Lula", "룰라"], ["Luna", "루나"], ["Lyft", "리프트"], ["Lyon", "리옹"], ["MAGA", "마가"], ["MOOC", "무크"],
    ["MQ-9", "엠큐나인"], ["Mark", "마크"], ["Merz", "메르츠"], ["Meta", "메타"], ["Mets", "메츠"], ["Modi", "모디"],
    ["Mpox", "엠폭스"], ["Muse", "뮤즈"], ["Musk", "머스크"], ["NAMA", "나마"], ["NEIS", "나이스"], ["NICE", "나이스"],
    ["NOAA", "노아"], ["Nike", "나이키"], ["Noem", "놈"], ["Novo", "노보"], ["Olam", "올람"], ["Opus", "오퍼스"],
    ["P2O5", "인산"], ["PISA", "피사"], ["PM10", "피엠십"], ["Padi", "파디"], ["Pará", "파라"], ["Qwen", "큐원"],
    ["RAND", "랜드"], ["RISE", "라이즈"], ["RQ-4", "알큐포"], ["Rabi", "라비"], ["Riau", "리아우"], ["SAGA", "사가"],
    ["SBTi", "에스비티아이"], ["SM-3", "에스엠쓰리"], ["SM-6", "에스엠식스"], ["SOFA", "소파"], ["SOFR", "소파"], ["SPAM", "스팸"],
    ["STEM", "스템"], ["SaaS", "사스"], ["Seng", "셍"], ["Siri", "시리"], ["Sony", "소니"], ["Sora", "소라"],
    ["Spam", "스팸"], ["T-50", "티오십"], ["TASS", "타스"], ["TEPS", "텝스"], ["TIME", "타임"], ["Temu", "테무"],
    ["Toss", "토스"], ["Tron", "트론"], ["UNEP", "유넵"], ["USDA", "유에스디에이"], ["USIM", "유심"], ["Uber", "우버"],
    ["Ueda", "우에다"], ["Vale", "발레"], ["Vera", "베라"], ["Visa", "비자"], ["WADA", "와다"], ["Web3", "웹쓰리"],
    ["Wuxi", "우시"], ["XBOX", "엑스박스"], ["Xbox", "엑스박스"], ["YARA", "야라"], ["Yale", "예일"], ["Yara", "야라"],
    ["Yelp", "옐프"], ["Zara", "자라"], ["Zika", "지카"], ["Zoom", "줌"], ["a16z", "에이식스틴지"], ["aT센터", "에이티센터"],
    ["dLLM", "디엘엘엠"], ["eBay", "이베이"], ["eSIM", "이심"], ["iMac", "아이맥"], ["iPad", "아이패드"], ["mRNA", "엠알엔에이"],
    ["mpox", "엠폭스"], ["sLLM", "에스엘엘엠"], ["tael", "냥"], ["A.X", "에이닷엑스"], ["ACE", "에이스"], ["Arm", "암"],
    ["B-2", "비투"], ["B2B", "비투비"], ["B2C", "비투씨"], ["B2G", "비투지"], ["BYD", "비야디"], ["C2C", "씨투씨"],
    ["CH4", "씨에이치포"], ["CO2", "씨오투"], ["CO₂", "씨오투"], ["D.C", "디씨"], ["D2C", "디투씨"], ["DAX", "닥스"],
    ["Dow", "다우"], ["E10", "이텐"], ["E15", "이피프틴"], ["E20", "이트웬티"], ["E27", "이트웬티세븐"], ["E30", "이서티"],
    ["E85", "이에이티파이브"], ["EXO", "엑소"], ["FED", "연준"], ["Fed", "연준"], ["G2G", "지투지"], ["H20", "에이치이십"],
    ["Huế", "후에"], ["ICE", "아이스"], ["IVE", "아이브"], ["Inc", "인크"], ["IoT", "아이오티"], ["Jio", "지오"],
    ["K+S", "케이플러스에스"], ["K2O", "케이투오"], ["KCl", "케이씨엘"], ["Kia", "기아"], ["LIV", "리브"], ["Ltd", "리미티드"],
    ["N2O", "아산화질소"], ["NH3", "암모니아"], ["NIO", "니오"], ["NO2", "이산화질소"], ["NOx", "녹스"], ["Nio", "니오"],
    ["O2O", "오투오"], ["Our", "아워"], ["P2P", "피투피"], ["PIM", "핌"], ["PS5", "피에스파이브"], ["PS6", "피에스식스"],
    ["PSY", "싸이"], ["PhD", "피에이치디"], ["PwC", "피더블유씨"], ["SKY", "스카이"], ["SO2", "이산화황"], ["SOx", "속스"],
    ["Sam", "샘"], ["SoC", "에스오씨"], ["Tim", "팀"], ["VIX", "빅스"], ["Veo", "비오"], ["WSJ", "월스트리트저널"],
    ["Wiz", "위즈"], ["iOS", "아이오에스"], ["iPS", "아이피에스"], ["sLM", "에스엘엠"], ["xAI", "엑스에이아이"], ["E5", "이파이브"],
    ["F1", "에프원"], ["K2", "케이투"], ["K9", "케이나인"], ["TV", "티브이"], ["Xi", "시진핑"], ["aT", "에이티"],
    ["pH", "피에이치"], ["tv", "티브이"],
  ];
  // 단위: [쓴 글, 숫자 뒤에서 읽는 말, 숫자 없이도 바꿀지(1), 숫자 앞에 붙는 말(시속·리터당)]
  const DICT_UNITS = [
    ["bushels", "부셸", 0, ""], ["EFLOPS", "엑사플롭스", 0, ""], ["PFLOPS", "페타플롭스", 0, ""], ["TFLOPS", "테라플롭스", 0, ""], ["bushel", "부셸", 0, ""],
    ["kg/10a", "킬로그램", 0, "십 아르당"], ["km/kWh", "킬로미터", 0, "킬로와트시당"], ["tCO2eq", "이산화탄소환산톤", 0, ""], ["Bq/kg", "베크렐", 0, "킬로그램당"], ["CO2eq", "이산화탄소 환산", 0, ""],
    ["FLOPS", "플롭스", 1, ""], ["MMBTU", "백만 비티유", 0, ""], ["MMBtu", "백만 비티유", 1, ""], ["Wh/kg", "와트시", 0, "킬로그램당"], ["acres", "에이커", 0, ""],
    ["bbl/d", "배럴", 0, "하루"], ["bu/ac", "부셸", 0, "에이커당"], ["kg/ha", "킬로그램", 0, "헥타르당"], ["kgf·m", "킬로그램포스미터", 0, ""], ["knots", "노트", 0, ""],
    ["mS/cm", "밀리지멘스퍼센티미터", 0, ""], ["mSv/h", "밀리시버트", 0, "시간당"], ["mg/dL", "밀리그램", 0, "데시리터당"], ["mg/kg", "밀리그램", 0, "킬로그램당"], ["mm/hr", "밀리미터", 0, "시간당"],
    ["mmBtu", "백만 비티유", 0, ""], ["tCO2e", "이산화탄소환산톤", 0, ""], ["°Brix", "브릭스", 0, ""], ["µSv/h", "마이크로시버트", 0, "시간당"], ["µg/m³", "마이크로그램", 0, "세제곱미터당"],
    ["μSv/h", "마이크로시버트", 0, "시간당"], ["μg/m3", "마이크로그램", 0, "세제곱미터당"], ["μg/m³", "마이크로그램", 0, "세제곱미터당"], ["Bq/L", "베크렐", 0, "리터당"], ["Brix", "브릭스", 0, ""],
    ["GB/s", "기가바이트", 0, "초당"], ["Gbps", "기가비피에스", 0, ""], ["Kbps", "킬로비피에스", 0, ""], ["Kcal", "킬로칼로리", 0, ""], ["MB/s", "메가바이트", 0, "초당"],
    ["Mbps", "메가비피에스", 0, ""], ["Mtoe", "백만 티오이", 0, ""], ["TB/s", "테라바이트", 0, "초당"], ["Tbps", "테라비피에스", 0, ""], ["Wh/L", "와트시", 0, "리터당"],
    ["acre", "에이커", 0, ""], ["brix", "브릭스", 0, ""], ["bu/a", "부셸", 0, "에이커당"], ["dS/m", "데시지멘스퍼미터", 0, ""], ["g/km", "그램", 0, "킬로미터당"],
    ["inch", "인치", 0, ""], ["kbps", "킬로비피에스", 0, ""], ["kcal", "킬로칼로리", 1, ""], ["kg/a", "킬로그램", 0, "아르당"], ["kg·m", "킬로그램미터", 0, ""],
    ["km/L", "킬로미터", 0, "리터당"], ["km/s", "킬로미터", 0, "초속"], ["m3/s", "세제곱미터", 0, "초당"], ["mbar", "밀리바", 0, ""], ["mg/L", "밀리그램", 0, "리터당"],
    ["mg/l", "밀리그램", 0, "리터당"], ["mm/h", "밀리미터", 0, "시간당"], ["mmHg", "수은주밀리미터", 0, ""], ["m³/s", "세제곱미터", 0, "초당"], ["nits", "니트", 0, ""],
    ["sqft", "제곱피트", 0, ""], ["t/ha", "톤", 0, "헥타르당"], ["tons", "톤", 0, ""], ["㎍/m³", "마이크로그램", 0, "세제곱미터당"], ["Btu", "비티유", 1, ""],
    ["GHz", "기가헤르츠", 0, ""], ["GPa", "기가파스칼", 0, ""], ["GWp", "기가와트피크", 0, ""], ["KWh", "킬로와트시", 0, ""], ["Kwh", "킬로와트시", 0, ""],
    ["MBq", "메가베크렐", 0, ""], ["MHz", "메가헤르츠", 0, ""], ["MPa", "메가파스칼", 0, ""], ["MVA", "메가볼트암페어", 0, ""], ["MWp", "메가와트피크", 0, ""],
    ["N·m", "뉴턴미터", 0, ""], ["THz", "테라헤르츠", 0, ""], ["Ton", "톤", 0, ""], ["atm", "기압", 0, ""], ["b/d", "배럴", 0, "하루"],
    ["bar", "바", 0, ""], ["bbl", "배럴", 1, ""], ["bpd", "배럴", 0, "하루"], ["bps", "베이시스포인트", 0, ""], ["cal", "칼로리", 0, ""],
    ["cm2", "제곱센티미터", 0, ""], ["cm²", "제곱센티미터", 0, ""], ["cm³", "세제곱센티미터", 0, ""], ["dBA", "데시벨", 0, ""], ["dpi", "디피아이", 0, ""],
    ["fps", "에프피에스", 0, ""], ["ft²", "제곱피트", 0, ""], ["g/L", "그램", 0, "리터당"], ["gal", "갤런", 0, ""], ["hPa", "헥토파스칼", 0, ""],
    ["hrs", "시간", 0, ""], ["kBq", "킬로베크렐", 0, ""], ["kHz", "킬로헤르츠", 0, ""], ["kPa", "킬로파스칼", 0, ""], ["kVA", "킬로볼트암페어", 0, ""],
    ["kWh", "킬로와트시", 1, ""], ["kWp", "킬로와트피크", 0, ""], ["kgf", "킬로그램포스", 0, ""], ["kwh", "킬로와트시", 0, ""], ["lbs", "파운드", 0, ""],
    ["mAh", "밀리암페어시", 0, ""], ["mSv", "밀리시버트", 0, ""], ["mcg", "마이크로그램", 0, ""], ["min", "분", 0, ""], ["mm2", "제곱밀리미터", 0, ""],
    ["mm²", "제곱밀리미터", 0, ""], ["mph", "마일", 0, "시속"], ["nit", "니트", 0, ""], ["nmi", "해리", 0, ""], ["ozt", "트로이온스", 0, ""],
    ["ppb", "피피비", 0, ""], ["ppi", "피피아이", 0, ""], ["ppm", "피피엠", 1, ""], ["ppt", "피피티", 0, ""], ["psi", "피에스아이", 0, ""],
    ["rpm", "알피엠", 0, ""], ["sec", "초", 0, ""], ["toe", "티오이", 0, ""], ["ton", "톤", 0, ""], ["°Bx", "브릭스", 0, ""],
    ["µSv", "마이크로시버트", 0, ""], ["μSv", "마이크로시버트", 0, ""], ["㎍/㎥", "마이크로그램", 0, "세제곱미터당"], ["㎥/s", "세제곱미터", 0, "초당"], ["%P", "퍼센트포인트", 0, ""],
    ["Ah", "암페어시", 0, ""], ["BP", "베이시스포인트", 0, ""], ["Bq", "베크렐", 0, ""], ["EB", "엑사바이트", 0, ""], ["GJ", "기가줄", 0, ""],
    ["Gb", "기가비트", 0, ""], ["Gt", "기가톤", 0, ""], ["Gy", "그레이", 0, ""], ["HP", "마력", 0, ""], ["Hz", "헤르츠", 0, ""],
    ["KG", "킬로그램", 0, ""], ["KM", "킬로미터", 0, ""], ["KW", "킬로와트", 0, ""], ["Kg", "킬로그램", 1, ""], ["Km", "킬로미터", 0, ""],
    ["Kw", "킬로와트", 0, ""], ["MJ", "메가줄", 0, ""], ["MM", "밀리미터", 0, ""], ["MT", "톤", 0, ""], ["Mb", "메가비트", 0, ""],
    ["Mt", "메가톤", 0, ""], ["Nm", "뉴턴미터", 0, ""], ["PB", "페타바이트", 0, ""], ["Pa", "파스칼", 0, ""], ["Sv", "시버트", 0, ""],
    ["TW", "테라와트", 0, ""], ["Tb", "테라비트", 0, ""], ["Wh", "와트시", 0, ""], ["ZB", "제타바이트", 0, ""], ["ac", "에이커", 0, ""],
    ["bu", "부셸", 0, ""], ["cc", "시시", 0, ""], ["cm", "센티미터", 1, ""], ["dB", "데시벨", 0, ""], ["dL", "데시리터", 0, ""],
    ["ft", "피트", 0, ""], ["ha", "헥타르", 1, ""], ["hp", "마력", 0, ""], ["hr", "시간", 0, ""], ["kA", "킬로암페어", 0, ""],
    ["kB", "킬로바이트", 0, ""], ["kJ", "킬로줄", 0, ""], ["kL", "킬로리터", 0, ""], ["kN", "킬로뉴턴", 0, ""], ["kV", "킬로볼트", 0, ""],
    ["kg", "킬로그램", 1, ""], ["km", "킬로미터", 1, ""], ["kΩ", "킬로옴", 0, ""], ["lb", "파운드", 0, ""], ["m3", "세제곱미터", 0, ""],
    ["mA", "밀리암페어", 0, ""], ["mV", "밀리볼트", 0, ""], ["mW", "밀리와트", 0, ""], ["mi", "마일", 0, ""], ["mm", "밀리미터", 1, ""],
    ["ms", "밀리초", 0, ""], ["m³", "세제곱미터", 0, ""], ["ng", "나노그램", 0, ""], ["nm", "나노미터", 0, ""], ["ns", "나노초", 0, ""],
    ["oz", "온스", 1, ""], ["tf", "톤포스", 0, ""], ["yd", "야드", 0, ""], ["°F", "도", 0, "화씨"], ["µg", "마이크로그램", 0, ""],
    ["µm", "마이크로미터", 0, ""], ["µs", "마이크로초", 0, ""], ["μL", "마이크로리터", 0, ""], ["μm", "마이크로미터", 0, ""], ["μs", "마이크로초", 0, ""],
    ["V", "볼트", 0, ""], ["W", "와트", 0, ""], ["l", "리터", 0, ""], ["Å", "옹스트롬", 0, ""], ["Ω", "옴", 0, ""],
    ["℉", "도", 0, "화씨"], ["㎃", "밀리암페어", 0, ""], ["㎅", "킬로바이트", 0, ""], ["㎆", "메가바이트", 0, ""], ["㎇", "기가바이트", 0, ""],
    ["㎈", "칼로리", 0, ""], ["㎉", "킬로칼로리", 0, ""], ["㎎", "밀리그램", 0, ""], ["㎐", "헤르츠", 0, ""], ["㎑", "킬로헤르츠", 0, ""],
    ["㎒", "메가헤르츠", 0, ""], ["㎓", "기가헤르츠", 0, ""], ["㎖", "밀리리터", 0, ""], ["㎗", "데시리터", 0, ""], ["㎘", "킬로리터", 0, ""],
    ["㎚", "나노미터", 0, ""], ["㎛", "마이크로미터", 0, ""], ["㎟", "제곱밀리미터", 0, ""], ["㎠", "제곱센티미터", 0, ""], ["㎤", "세제곱센티미터", 0, ""],
    ["㎥", "세제곱미터", 0, ""], ["㎧", "미터", 0, "초속"], ["㎩", "파스칼", 0, ""], ["㎪", "킬로파스칼", 0, ""], ["㎫", "메가파스칼", 0, ""],
    ["㎱", "나노초", 0, ""], ["㎲", "마이크로초", 0, ""], ["㎳", "밀리초", 0, ""], ["㎸", "킬로볼트", 0, ""], ["㎽", "밀리와트", 0, ""],
    ["㏃", "베크렐", 0, ""], ["㏄", "시시", 0, ""], ["㏈", "데시벨", 0, ""], ["㏋", "마력", 0, ""], ["㏙", "피피엠", 0, ""],
    ["㏜", "시버트", 0, ""],
  ];
  // 숫자·기호 바꿈 (data/pron-rules.json)
  const RULES = [
    ["㈜|\\(주\\)|㈔|\\(사\\)(?=[가-힣])", ""],
    ["[①-⑳➀-➓❶-❿]\\s?", " "],
    ["‥", "…"],
    ["\\.{2,}(?=[\\d'\"‘“])", "… "],
    ["＜", "<"],
    ["＞", ">"],
    ["(?<![\\d,.])(\\d{1,2}),(\\d{2}),(\\d{2}),(\\d{3})(?![\\d,])", "$1$2$3$4"],
    ["(?<![\\d,.])(\\d{1,2}),(\\d{2}),(\\d{3})(?![\\d,])", "$1$2$3"],
    ["((?:19|20)\\d{2})\\s?[./-]\\s?0?(\\d{1,2})\\s?[./-]\\s?0?(\\d{1,2})(?!\\d)\\.?", "$1년 $2월 $3일"],
    ["((?:19|20)\\d{2})\\.0([1-9])(?![\\d.]|\\s?[%가-힣A-Za-z])", "$1년 $2월"],
    ["(?<![\\d.,:])0([1-9])(?=(?:월|일|시|분)(?![가-힣]{2}))", "$1"],
    ["(\\d)\\s?¢", "$1 센트"],
    ["(\\d)\\s?(%p|%포인트|%|℃|㎏|kg|ha|km|톤|만|억|조)\\s?[-–]\\s?(?=\\d)", "$1$2에서 "],
    ["(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?~\\s?(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?에서\\s?(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?~\\s?(?=\\d)", "$1 내지 $2에서 $3 내지 "],
    ["(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?(?:년|연)(?![가-힣]{2})", "연 $1"],
    ["(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?일(?![가-힣]{2})", "하루 $1"],
    ["(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?월(?![가-힣]{2})", "월 $1"],
    ["(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터))\\s?/\\s?(시간|마리|포대|포|병|개|평|건|대)(?![가-힣]{2})", "$2당 $1"],
    ["(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터))\\s?/\\s?10\\s?a(?![A-Za-z가-힣]{2})", "10아르당 $1"],
    ["(?<![A-Za-z])((?:IS|ISO|IEC|KS|EN|BS|ASTM)(?:[ /-]?[A-Z]{1,3})?[ -]?\\d[\\d-]*):(?=(?:19|20)\\d{2})", "$1, "],
    ["(?<![A-Za-z0-9])([A-Z])-([1-9])-([1-9])(?![\\d-])", "{abc1}{en2} {en3}"],
    ["(?<![A-Za-z0-9.])([A-Z]{1,3})([24])([A-Z]{1,3})(?![A-Za-z0-9])", "{abc1}{en2}{abc3}"],
    ["(?<![\\d+])1\\+\\+(?![\\d+])", "투플러스"],
    ["(?<![\\d+])1\\+(?=\\s?(?:등급|한우|급))", "원플러스"],
    ["(?<![\\d+])1\\s?\\+\\s?1(?!\\d|\\s?=)", "원 플러스 원"],
    ["(?<![\\d+])2\\s?\\+\\s?1(?=\\s?(?:행사|증정|상품|할인|이벤트))", "투 플러스 원"],
    ["(\\d)\\s?\\+\\s?(?=[\\dNnα])", "$1 플러스 "],
    ["α", "알파"],
    ["(?<![A-Za-z])FY\\s?((?:19|20)\\d{2})[-–/](\\d{2})(?!\\d)", "$1 $2 회계연도"],
    ["(?<![A-Za-z])FY\\s?'?(\\d{2}|(?:19|20)\\d{2})(?!\\d)(?:년(?!도)|년도)?", "$1 회계연도"],
    ["((?:19|20)\\d{2})[-–/](\\d{2})(?=\\s?(?:시즌|회계연도|학년도|년도|마케팅연도|양곡연도))", "$1 $2"],
    ["((?:19|20)\\d{2})\\s?[~-]\\s?((?:19|20)\\d{2})(학년도|년도|시즌|회계연도)", "{sino1}에서 {sino2} $3"],
    ["(?<![\\d.,])(\\d)\\s?[xX×]\\s?(\\d)(?=\\s?(?:근무|휴무|농구))", "$1 대 $2"],
    ["(?<![A-Za-z\\d.,])(\\d{1,5})\\s?[xX]\\s?(?=\\d)", "$1 곱하기 "],
    ["(그록|제미나이|소넷|오퍼스|하이쿠|페이블|큐원|딥시크|윈도|플레이스테이션|아이폰|스위치|타입|레벨|시즌|파트|챕터|Grok|Gemini|Sonnet|Opus|Haiku|Fable|Qwen|Windows|PlayStation|iPhone|Level|Season|Part)\\s([1-9])(?![\\d.,~-]\\d|\\d|\\s?(?:개|명|대|월|년|일|위|번|차|%|배|곳|세|시|종|회|분|만|억|천|단계|주))", "$1 {en2}"],
    ["(?<![\\d.,월~-])(?<!월 )(?=1\\s?[~-]\\s?2|2\\s?[~-]\\s?3|3\\s?[~-]\\s?4|4\\s?[~-]\\s?5|5\\s?[~-]\\s?6|6\\s?[~-]\\s?7|7\\s?[~-]\\s?8|8\\s?[~-]\\s?9)([1-9])\\s?[~-]\\s?([2-9])\\s?(년(?!대|생|형|산|도|월)|주(?!년|차|일|자|택|식|요)|개월|분(?!기|의|야)|초(?!등|기)|회(?!차|의|사)|일(?=\\s?(?:간|동안|정도|만에|안에|내|뒤|후|쯤|가량|마다|이내)))", "{sino1}{sino2} $3"],
    ["((?:원전|원자로|발전기|터빈|미사일|드론|무인기|헬기|전투기|항공기|비행기|위성|로켓|발사대|보일러|고로|승강기|엘리베이터|크레인|충전기|저장탱크|탱크|고분|무덤|SMR)[가-힣]{0,2}[ ,]{1,2}(?:[가-힣]{1,4} ){0,2})(?<!제)([1-9]\\d?)기(?![가-힣]*생|압|술|관|준|존|업|록)", "$1{nat2} 기"],
    ["(?<![\\d.,제])([1-9]\\d?)기(?=(?:의|를)?\\s?(?:원전|원자로|미사일|탄도미사일|드론|무인기|위성|풍력|가스터빈|발전기|발사대)(?![가-힣]*(?:사업|계획)))", "{nat1} 기"],
    ["((?:전투기|드론|버스|차량|트랙터|헬기|전차|장갑차|자주포|트럭|택시|승용차|항공기|여객기|콤바인|이앙기|로봇|서버|충전기|카메라|KF-21|F-\\d{2}[A-Z]?|K[29][A-Z]?)[가-힣]{0,2} )(\\d{0,2}0)대(?![가-힣]*(?:남|여|운전|청|직))", "$1$2 대"],
    ["(?<![\\d.,])(\\d{1,3})번(?=\\s?(?:주간|주간고속|고속|연방)\\s?(?:고속)?(?:도로|하이웨이))", "{sino1} 번"],
    ["(\\d)점(?=[^가-힣]|[을를이가은는도만에의과]|차)", "$1 점"],
  ];
  // </사전>

  // '역(驛)' 앞 받침에 ㄴ이 덧나고 ㄹ 뒤에서는 ㄹ로 (서울역 [서울력], 강남역 [강남녁]).
  // 지역·영역·구역·무역·방역처럼 '역'이 붙어 한 낱말인 말(보호구역, 자유무역)은 뺀다.
  const NOT_STATION = /(지|영|구|권|해|수|무|방|검|통|번|징|용|병|공|노|배|광|현|반)$/;
  // 문장 첫머리 이음말 뒤에서 쉰다
  const LEAD = /^(그러나|하지만|그런데|그러면서|또한|한편|특히|다만|따라서|아울러|반면|게다가|결국|실제로|앞서|이에 따라|이와 함께|이에 대해)\s+(?!,)/;
  // 긴 문장에서 이음 끝(-고 -며 -면서 -지만 -는데 -으나 -라며) 뒤에서 쉰다
  const LINK = /(했고|됐고|였고|었고|았고|겠고|있고|없고|이고|하며|되며|이며|으며|었으며|였으며|했으며|면서|지만|는데|은데|으나|었으나|했으나|라며|다며)\s/g;

  const isSyl = (c) => c >= 0xac00 && c <= 0xd7a3;
  const jong = (c) => (c - 0xac00) % 28;
  const TENSE = { 0: 1, 3: 4, 7: 8, 9: 10, 12: 13 }; // ㄱㄷㅂㅅㅈ → ㄲㄸㅃㅆㅉ
  function tense(ch) {
    const c = ch.charCodeAt(0);
    if (!isSyl(c)) return ch;
    const cho = Math.floor((c - 0xac00) / 588);
    return TENSE[cho] === undefined ? ch : String.fromCharCode(c + (TENSE[cho] - cho) * 588);
  }

  const escape = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  // '세 대가 부딪쳤다'의 대가는 값 가(價)가 아니다: 고유어 수 바로 뒤의 '대'로 시작하는 말은 두지 않는다
  const AFTER_COUNT = '(?<!(?:한|두|세|네|섯|곱|덟|홉|열|무|물|른|흔|쉰|순|든|십|백|천|십만|백만|천만))';
  const WORD_RES = WORDS.map(([w, say, not]) => [new RegExp(`${w[0] === '대' ? AFTER_COUNT : ''}(^|[^가-힣])${escape(w)}${not ? `(?!${not})` : ''}`, 'g'), say]);

  function words(s) {
    for (const [re, say] of WORD_RES) s = s.replace(re, (m, pre) => pre + say);
    return s;
  }

  // 관형형 -ㄹ 뒤 '수·것·줄·바'는 된소리 (제27항): 할 수 [할 쑤], 갈 것 [갈 껏]. '줄이다'는 아니다 (악취를 쭐이고, 2026-10-27)
  function adnominal(s) {
    return s.replace(/([가-힣]) (수|것|줄(?!이)|바)(?=[^가-힣]|$|[가도는밖조만을이은으에])/g, (m, a, b) => (jong(a.charCodeAt(0)) === 8 ? `${a} ${tense(b)}` : m));
  }

  function stations(s) {
    return s.replace(/([가-힣]{2,})역(?=[^가-힣]|$|에|으로|까지|앞|광장|사거리|인근|일대|부근|과|의|은|을|이|도)/g, (m, name) => {
      if (NOT_STATION.test(name)) return m;
      const j = jong(name.charCodeAt(name.length - 1));
      if (j === 0) return m; // 받침이 없으면 덧나지 않는다 (교대역 [교대역])
      return name + (j === 8 ? '력' : '녁');
    });
  }

  // 띄어 읽기: 문장마다 이음말 뒤, '~에 따르면' 뒤, 긴 문장의 이음 끝 뒤에 쉼표
  // 특히·또한 같은 말 바로 뒤가 꾸미는 말이면 쉬지 않는다: '특히, 중요한 것은'은 말이 끊겼다 (2026-10-27)
  const ADN = /^[가-힣]*(?:한|은|는|인|된|던|운|른|린|진|난|할|될|울)$/;
  function pauses(s) {
    return s.replace(/[^.?!]+[.?!]*/g, (sent) => {
      const lead = sent.match(/^\s*/)[0];
      let t = sent.slice(lead.length).replace(LEAD, (m, w, at, all) => (/^(특히|또한|다만|결국|실제로|앞서)$/.test(w) && ADN.test(all.slice(m.length).split(/\s/)[0]) ? m : `${w}, `));
      t = t.replace(/(에 따르면)\s(?!,)/g, '$1, ');
      if (t.length >= 30) {
        t = t.replace(LINK, (m, end, at, all) => {
          const before = all.slice(0, at).split(',').pop();
          const after = all.slice(at + m.length).split(/[,.?!]/)[0];
          // 이음 끝 바로 뒤가 같은 꾸밈 안이면 쉬지 않는다 (주인 '말이 엉뚱하게 떨어진다', 2026-10-27)
          const next = all.slice(at + m.length).split(/\s+/);
          if (end === '이고' && /적$/.test(before) && /^[가-힣]+(?:적인|한|운|은|른)$/.test(next[0])) return m; // 자율적이고 민주적인 조직
          if (/(?:며|면서)$/.test(end) && !/[라다]며$/.test(end) && /^[가-힣]{2,}(?:하는|되는)$/.test(next[0])) return m; // 결합하며 급변하는 시대
          if (/[라다]며$/.test(end) && /게$/.test(next[0]) && /^[가-힣]+(?:은|는|한|된|던|운)$/.test(next[1] || '')) return m; // 입법이라며 의기양양하게 내놓은
          return before.length >= 12 && after.length >= 10 ? `${end}, ` : m;
        });
      }
      return lead + t;
    });
  }

  // 숫자는 방송 뉴스처럼 읽는다 (KBS·국립국어원 표준 발음):
  // - 한자어 수가 기본: 이천이십육 년, 천이백삼십사 원, 십이만 삼천 명이 아니라 세는 말이면 고유어(아래)
  // - 소수점은 [쩜]으로 이어 읽고 소수 아래는 한 자리씩: 3.5% → 삼쩜오 퍼센트, 0.25%p → 영쩜이오 퍼센트포인트
  // - 세는 말(명·개·곳·번·배·대·시간·번째…) 앞 1~99는 고유어: 세 명, 스물한 개, 두 배, 첫 번째. 1~2명 → 한두 명
  // - 시각은 열두 시까지 고유어(오후 세 시 삼십 분), 15:30 → 십오 시 삼십 분. 6월·10월은 유월·시월, 3달·4달은 석 달·넉 달
  // - 제3차·5대 그룹·20대처럼 순서·이름이면 한자어. -3%는 마이너스, -5℃는 영하, +는 플러스, 1/3은 삼분의 일
  // - 단위(km·kg·㎡·MW…)와 통화 기호($·€·¥·£)는 말로, 영문과 붙은 숫자(GPT-4, 5G)는 그대로 둔다
  const DIG = ['영', '일', '이', '삼', '사', '오', '육', '칠', '팔', '구'];
  const N1 = ['', '한', '두', '세', '네', '다섯', '여섯', '일곱', '여덟', '아홉'];
  const N10 = ['', '열', '스물', '서른', '마흔', '쉰', '예순', '일흔', '여든', '아흔'];
  // 모델명의 한 자리 숫자는 영어로 (EV9 이브이나인, 아이오닉 5 아이오닉 파이브)
  const EN = ['제로', '원', '투', '쓰리', '포', '파이브', '식스', '세븐', '에잇', '나인'];
  // 전화번호는 한 자리씩, 0은 '공'
  const tel = (d) => d.split('').map((c) => (c === '0' ? '공' : DIG[c])).join('');
  const UNITS = {
    '%p': '퍼센트포인트', '%포인트': '퍼센트포인트', '%': '퍼센트', '퍼센트포인트': '퍼센트포인트', '퍼센트': '퍼센트',
    'km/h': '킬로미터', kWh: '킬로와트시', MWh: '메가와트시', GWh: '기가와트시', TWh: '테라와트시', kW: '킬로와트', MW: '메가와트', GW: '기가와트',
    'km²': '제곱킬로미터', km2: '제곱킬로미터', '㎢': '제곱킬로미터', km: '킬로미터', kg: '킬로그램', mg: '밀리그램', 'μg': '마이크로그램', '㎍': '마이크로그램',
    cm: '센티미터', mm: '밀리미터', ml: '밀리리터', mL: '밀리리터', '㎡': '제곱미터', 'm²': '제곱미터', m2: '제곱미터', m: '미터', g: '그램', t: '톤',
    'ℓ': '리터', L: '리터', ha: '헥타르', ppm: '피피엠', bp: '베이시스포인트', GB: '기가바이트', TB: '테라바이트', MB: '메가바이트', '℃': '도', '°C': '도', '°': '도',
  };
  UNITS['m/s'] = '미터';
  const PRE = {}; // 숫자 앞에 붙여 읽는 말: 리터당 오백 밀리그램, 화씨 백 도, 하루 이백만 배럴
  for (const [u, sound, , pre] of DICT_UNITS) if (!UNITS[u]) { UNITS[u] = sound; if (pre) PRE[u] = pre; }
  const UNIT = [...new Set(['%p', '%포인트', '%', '퍼센트포인트', '퍼센트', 'km/h', 'm/s', 'kWh', 'MWh', 'GWh', 'TWh', 'kW', 'MW', 'GW', 'km²', 'km2', '㎢', 'km', 'kg', 'mg', 'μg', '㎍', 'cm', 'mm', 'ml', 'mL', '㎡', 'm²', 'm2', 'm', 'g', 't', 'ℓ', 'L', 'ha', 'ppm', 'bp', 'GB', 'TB', 'MB', '℃', '°C', '°', ...DICT_UNITS.map((x) => x[0])])]
    .sort((a, b) => b.length - a.length).map(escape).join('|');
  // 마이너스는 앞이 비었을 때만 (코로나-19의 -는 마이너스가 아니다)
  const NUM = new RegExp(`(?<![\\w.-])(?:(?<![^\\s(])(-))?(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.(\\d+))?(?:\\s*(${UNIT})(?![A-Za-z])|(?!\\.?\\d)(?![A-Za-z]))`, 'g');
  // 1~99를 고유어로 읽는 세는 말 (개월·개국·달러·통화·번지·번 출구처럼 한자어로 읽는 말은 뺀다)
  const COUNTER = '번째|시간|군데|차례|켤레|송이|그루|마리|가지|사람|그릇|자루|봉지|포기|마디|끼(?!리)|개(?!월|국|사|년|소|항|교|층|조)|명|살|곳|달(?!러)|가구|바퀴|병(?!원|사|력|역|합|행|충|실|무|상|동|과|장|균)'
    + '|권(?!리|한|역|고|자|위)|잔(?!액|고|여)|벌(?!금|써|어)|채(?!권)|척|통(?!화|신|계|합|과|령)|장(?!관|기|애|면)|배(?!럴)'
    + '|발(?=[을이의은로만도씩]?(?:[\\s,.]|$))|편(?=[을이의은만도씩과]?(?:[\\s,.]|$))|쌍(?!둥|방|용)|골(?=[을이의은로만도씩차]?(?:[\\s,.]|$))|칸(?!막|쿤)|컵(?!대|라|스)|농가|건(?!설|물|강|축|전|조|지|너|네|반|초|립|국|배|달|폐|평|어|담|의(?:안|서|문|했|하|사))'
    + '|번(?!째|지|호|길)(?!\\s?(?:출구|국도|지방도|도로|버스|타자|홀|게이트|트랙|채널|레인|환자|확진자|후보))';
  const NATIVE = new RegExp(`^\\s?(?:${COUNTER})`);
  // 한자어로 읽은 숫자 뒤에 띄울 세는 말. 시·분도 띄운다: 십오 시 삼십 분 (붙이면 '십오시삼십분'처럼 뭉개졌다, 2026-11-23). 삼분의 일·일분기는 그대로
  const SPACE_BEFORE = new RegExp(`^(?:${COUNTER}|원|건|톤|명|곳|회|팀|석(?!유|탄|방|사|굴)|두(?![가-힣]{2}|번|배)|종(?!목|료|류|합|사|자|교|전|일|가|결|편|속|로|점)|센트|마일|점|배(?!럴|당|추|달|송|급|터|구)|분(?![의기야석류리노양산할배자위단열쟁란해포업비사신명담출권교과수모진광점당화])|시(?!간|장|즌|청|민|군|의회|의원|도|정|각|점|대|공|설|리즈)|헥타르|킬로그램|킬로미터|미터|리터|에이커|배럴|그램)`); // 한글로 쓴 단위도 띄운다: 삼천오백구십일 헥타르 (2026-11-27)
  // 차량·기계를 세는 '대' (5대 그룹·20대 남성은 한자어)
  const DAE = /^\s?대(?=[가를의는도만와씩로에]|\s(?:이상|이하|가량|정도|씩|분)|[,.?!]|$)/;
  const CLOCK = /^\s?시(?!간|장|즌|청|민|군|의회|의원|도|정|각|점|대|공|설|리즈)/;
  // 1~2명 → 한두 명, 3~4개 → 서너 개
  const ROUGH = { 1: '한두', 2: '두세', 3: '서너', 4: '네다섯', 5: '대여섯', 6: '예닐곱', 7: '일고여덟' };
  const RANGE = new RegExp(`(?<![\\d.,])(\\d{1,2})\\s*(?:~|-|에서\\s?)(\\d{1,2})(\\s?)(${COUNTER}|대(?=[가를의는도만와씩로\\s,.]|$))`, 'g');
  // 나라마다 통화 이름: 기호나 코드(US$·R$·₹·₫·USD·VND…)를 그 나라 돈 이름으로. ¥는 중국 얘기면 위안, 아니면 엔
  const MONEY = {
    'US$': '달러', 'A$': '호주달러', 'AU$': '호주달러', 'C$': '캐나다달러', 'CA$': '캐나다달러', 'HK$': '홍콩달러', 'S$': '싱가포르달러',
    'NT$': '대만달러', 'NZ$': '뉴질랜드달러', 'R$': '헤알', 'Rp': '루피아', 'Rs.': '루피', 'Rs': '루피', 'RM': '링깃',
    '$': '달러', '€': '유로', '£': '파운드', '₩': '원', '₹': '루피', '₫': '동', '₽': '루블', '฿': '바트', '₱': '페소', '₺': '리라', '₦': '나이라', '₴': '흐리브냐',
  };
  const CODES = {
    USD: '달러', EUR: '유로', JPY: '엔', CNY: '위안', RMB: '위안', GBP: '파운드', KRW: '원', VND: '동', INR: '루피', BRL: '헤알', RUB: '루블',
    IDR: '루피아', THB: '바트', AUD: '호주달러', CAD: '캐나다달러', CHF: '스위스프랑', HKD: '홍콩달러', SGD: '싱가포르달러', TWD: '대만달러',
    NZD: '뉴질랜드달러', MXN: '멕시코페소', MYR: '링깃', SAR: '리얄', AED: '디르함', ZAR: '랜드', NGN: '나이라', EGP: '이집트파운드',
    PKR: '파키스탄루피', BDT: '타카', PLN: '즐로티', SEK: '크로나', NOK: '크로네', DKK: '크로네', ARS: '아르헨티나페소', CLP: '칠레페소', COP: '콜롬비아페소',
  };
  // 돈 이름 뒤 조사를 받침에 맞춘다: 100억을 → 백억 호주달러를, 2만으로 → 이만 동으로
  const JOSA = '(으로|로|을|를|은|는|과|와|이(?![가-힣])|가(?![가-힣]))?';
  const PAIRS = { 을: ['을', '를'], 를: ['을', '를'], 은: ['은', '는'], 는: ['은', '는'], 과: ['과', '와'], 와: ['과', '와'], 이: ['이', '가'], 가: ['이', '가'] };
  function josa(word, p) {
    if (!p) return word;
    const j = jong(word.charCodeAt(word.length - 1));
    if (p === '으로' || p === '로') return word + (j && j !== 8 ? '으로' : '로');
    return word + PAIRS[p][j ? 0 : 1];
  }
  const AMOUNT = '((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?)(\\s?[조억만천])?';
  const SIGN_RE = new RegExp(`(?<![A-Za-z])(${Object.keys(MONEY).sort((a, b) => b.length - a.length).map(escape).join('|')}|¥)\\s?${AMOUNT}${JOSA}`, 'g');
  const CODE = Object.keys(CODES).join('|');
  const CODE_AFTER = new RegExp(`${AMOUNT}\\s?(${CODE}|元|円|đ)(?![A-Za-z])${JOSA}`, 'g');
  const CODE_BEFORE = new RegExp(`(?<![A-Za-z])(${CODE})\\s?${AMOUNT}${JOSA}`, 'g');
  const CHINA = /중국|위안|인민폐|China|Chinese|CNY|RMB/;
  // 'A/B' 꼴의 '당': 3만 동/kg, $100/t, 500mg/L, 1,200원/kg (방송은 '킬로그램당 삼만 동'으로 읽는다)
  const PRE_BIG = new RegExp(`((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?(?:\\s?[조억만천])+)\\s?(${Object.keys(PRE).sort((a, b) => b.length - a.length).map(escape).join('|')})(?![A-Za-z])`, 'g');
  const PER = new RegExp(`((?:(?:US\\$|\\$|€|£|¥|₩)\\s?)?(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?(?:\\s?[조억만천])*\\s?(?:${UNIT}|원|달러|동|위안|엔|유로|루피아|루피|바트|헤알|링깃|페소|파운드|${CODE})?)\\s?\\/\\s?(${UNIT}|톤|킬로그램|리터|헥타르|배럴|부셸)(?![A-Za-z])`, 'g');

  // ---- 말하듯 읽기 (주인 2026-12-31): 사건 이름·돈의 크기·비료 성분비·기호. Pron.java의 prep과 같은 규칙 ----
  // 점 없이 쓴 사건 날짜: 419 혁명 → 4·19. 뒤에 사건 말이 올 때만 (419명, 911대는 수)
  const BARE_EVENT = /(?<![\d.,/·-])(419|518|516|610|625|815|911|1212|1026|315)(?=\s?(?:테러|혁명|민주혁명|항쟁|민주항쟁|민주화\s?운동|전쟁|참전|군사정변|쿠데타|의거|광복절|기념식|기념일|민주묘지|묘지|정신|유공자))/g;
  const dotDate = (d) => (d.length === 3 ? `${d[0]}·${d.slice(1)}` : `${d.slice(0, 2)}·${d.slice(2)}`);
  // 큰 수의 단위 → 0의 개수. 라크 십만, 크로르 천만 (인도), juta·miliar·triliun (인도네시아), triệu·tỷ (베트남)
  const SCALE = { K: 3, k: 3, thousand: 3, ribu: 3, 'nghìn': 3, M: 6, m: 6, mil: 6, mn: 6, million: 6, juta: 6, 'triệu': 6, B: 9, b: 9, bn: 9, billion: 9, miliar: 9, 'tỷ': 9, 'tỉ': 9,
    T: 12, tn: 12, trillion: 12, triliun: 12, lakh: 5, crore: 7, crores: 7, cr: 7, 'lakh crore': 12, 'lakh crores': 12, 'lakh cr': 12 };
  const scaleRe = (keys) => keys.sort((a, b) => b.length - a.length).join('|');
  const SCALE_ANY = scaleRe(Object.keys(SCALE)), SCALE_WORD = scaleRe(Object.keys(SCALE).filter((k) => k.length > 1)); // 한 글자(M·B)는 돈 기호 뒤에서만
  const N = '(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?';
  const SIGNS = `${Object.keys(MONEY).sort((a, b) => b.length - a.length).map(escape).join('|')}|¥`;
  const GOODS = '톤|킬로그램|킬로|리터|헥타르|에이커|배럴|부셸|파운드|온스|포대|평|마리|근|상자';
  const CASH = new RegExp(`(?<![A-Za-z])(${SIGNS}|${CODE})\\s?(${N})(?:\\s?(${SCALE_ANY})(?![A-Za-z]))?(?:\\s?[-–~]\\s?(?:${SIGNS})?\\s?(${N})(?:\\s?(${SCALE_ANY})(?![A-Za-z]))?)?(\\s?[조억만천])?(?:\\s?/\\s?(${UNIT}|${GOODS})(?![A-Za-z]))?${JOSA}`, 'g');
  const SCALED = new RegExp(`(?<![\\d.,A-Za-z])(${N})\\s?(${SCALE_WORD})(?![A-Za-z])`, 'g');
  const INDIA = new RegExp(`(루피\\s?)?(${N})\\s?(라크\\s?크로(?:르|레|어)|크로(?:르|레|어)|라크(?=\\s|$|[,.]|루피)|(?:lakh crores?|lakh cr|crores?|cr|lakh)(?![A-Za-z]))(\\s?루피)?${JOSA}`, 'g');
  const SIGN_BACK = new RegExp(`(${N})\\s?(€|₫|₽|₺|฿|₴)(?!\\s?\\d)${JOSA}`, 'g'); // 3.50 €, 15,000₫
  // 점이 천 자리, 쉼표가 소수점인 나라 돈: Rp 2.250 → 2250, R$ 3,45 → 3.45, 2.250루피아
  const DOT_BEFORE = /((?:Rp|R\$|₫|IDR|VND|BRL|COP|CLP)\s?)(\d{1,3}(?:\.\d{3})+)(?!\d)/g;
  const DOT_AFTER = /(?<![\d.,])(\d{1,3}(?:\.\d{3})+)(?=\s?(?:루피아|헤알|₫|đ|VND|IDR|BRL|동(?=[은을이의에과\s,.]|$)))/g;
  const COMMA_DECIMAL = /((?:Rp|R\$|₫|€|IDR|VND|BRL)\s?)(\d+),(\d{1,2})(?!\d)/g;
  const COMMA_BACK = /(?<![\d.,])(\d+),(\d{1,2})(?=\s?(?:€|유로|루피아|헤알))/g; // 3,50 €
  const EURO_DOT = /(€\s?)(\d{1,3}(?:\.\d{3})+)(?=,\d{1,2}(?!\d))|(€\s?)(\d{1,3}(?:\.\d{3}){2,})(?!\d)/g;

  /** 45.2 × 10^9 → '452억', 0.45 × 10^9 → '4억 5000만' */
  function big(n, zeros) {
    const [i, f = ''] = n.replace(/,/g, '').split('.');
    let d = (i + (f + '0'.repeat(zeros)).slice(0, zeros)).replace(/^0+/, '');
    const parts = [];
    for (const u of ['', '만', '억', '조']) {
      const g = u === '조' ? d : d.slice(-4);
      d = u === '조' ? '' : d.slice(0, -4);
      if (+g) parts.unshift(g.replace(/^0+/, '') + u);
    }
    return parts.join(' ') || '0';
  }

  // data/pron-rules.json의 바꿈을 차례대로. {en1} 영어 숫자, {sino1} 한자어 수, {nat1} 고유어 수, {abc1} 낱자, {josa1,2} 한자어 수 + 조사
  const RULE_RES = RULES.map(([re, to]) => [new RegExp(re, 'g'), to]);
  function rules(s) {
    for (const [re, to] of RULE_RES) {
      s = s.replace(re, (...g) => to.replace(/\$(\d)|\{(en|sino|nat|abc|josa)(\d)(?:,(\d))?\}/g, (m, n, f, a, b) => {
        if (n) return g[n] || '';
        if (f === 'en') return EN[g[a]];
        if (f === 'nat') return nativeNum(+g[a]);
        if (f === 'abc') return g[a].split('').map((c) => ABC[c.charCodeAt(0) - 65]).join('');
        return f === 'josa' ? josa(sino(g[a]), g[b]) : sino(g[a]);
      }));
    }
    return s;
  }

  const FRACTION_JOSA = new RegExp(`(\\d{1,3})분의 (\\d{1,3})(?![\\d.,]\\d|\\d)(?=[을를이가은는과와로])${JOSA}`, 'g'); // 1/4를 → 사분의 일을
  function prep(s) {
    s = s.replace(/[\u200b-\u200f\u2060\ufeff\u00ad]/g, '').replace(/⋯/g, '…').replace(/│/g, '|').replace(/[—―]{2,}/g, ', ');
    s = rules(s);
    s = s.replace(/(?<![\d·])\d{1,3}(?:\s?·\s?\d{1,3}){2,}(?!\d)/g, (m) => m.replace(/\s?·\s?/g, ', ')).replace(/(\d월)(?=\d)/g, '$1 '); // 9·10·15·21은 하나씩, 12월24일 → 12월 24일
    s = s.replace(BARE_EVENT, (m, d) => dotDate(d)).replace(/(?<![\d.,/·-])123(?=\s?(?:비상\s?계엄|계엄|내란))/g, '12·3').replace(/제주\s?43(?=\s?(?:사건|항쟁|희생자|유족|특별법|평화공원))/g, '제주 4·3');
    s = s.replace(/(?<![\d.,/·-])(?:9[./,]\s?11|911)(?=\s?(?:테러|이후|추모|희생자|생존자))/g, '9·11');
    // 비료 성분비: 15-15-15 → 십오, 십오, 십오. 4-4-2 포메이션은 사사이
    s = s.replace(/(?<![\d.,-])(\d{1,2})-(\d{1,2})-(\d{1,2})(?:-(\d{1,2}))?(?![\d-]|\.\d)(\s?(?:포메이션|전형|전술))?/g, (m, a, b, c, d, f) => (f ? [a, b, c, d].filter(Boolean).map(sino).join('') + f : [a, b, c, d].filter(Boolean).map(sino).join(', ')));
    // 분기·반기: 2Q 실적 → 2분기, 3Q26 → 26년 3분기, 1H26 → 26년 상반기 (자동차 Q3는 그대로)
    s = s.replace(/(?<![A-Za-z\d.,])([1-4])Q\s?'?(\d{2})(?!\d)/g, '$2년 $1분기').replace(/(?<![A-Za-z\d.,])([1-4])Q(?![A-Za-z\d])/g, '$1분기')
      .replace(/(?<![A-Za-z\d])Q([1-4])(?=\s?(?:실적|매출|영업|순이익|어닝|성장|가이던스|전망))/g, '$1분기')
      .replace(/(?<![A-Za-z\d.,])([12])H\s?'?(\d{2})(?!\d)/g, (m, h, y) => `${y}년 ${h === '1' ? '상' : '하'}반기`).replace(/(?<![A-Za-z\d.,])([12])H(?=\s?(?:실적|매출|영업|순이익|전망))/g, (m, h) => `${h === '1' ? '상' : '하'}반기`);
    // #1 → 일 번 (#1위는 1위). COP31 → 콥 삼십일, D-1 → 디 마이너스 일
    s = s.replace(/[#♯](?=\d{1,3}\s?(?:위|번|호|회|편|화|등))/g, '').replace(/[#♯](\d{1,3})(?!\d|[.,]\d|[A-Za-z])/g, (m, a) => `${sino(a)} 번`);
    s = s.replace(/(?<![A-Za-z])COP-?(\d{1,2})(?!\d|[.,]\d|\s?[만억조])/g, (m, a) => `콥 ${sino(a)}`).replace(/(?<![A-Za-z\d])D-(\d{1,3})(?!\d|[.,]\d|[A-Za-z])/g, (m, a) => `디 마이너스 ${sino(a)}`);
    // ↓3% → 3% 하락: 숫자에 붙은 화살표는 숫자 뒤에서 읽는다
    s = s.replace(/[ \t]*(?<![\d%])([↑↓])(\d[\d,]*(?:\.\d+)?\s?(?:%p|%포인트|%|퍼센트포인트|퍼센트|bp|[조억만천]*(?:원|달러|엔|위안|유로|톤|명|포인트)?))/g, (m, a, n) => ` ${n.trim()} ${a === '↑' ? '상승' : '하락'} `);
    s = s.replace(/(\d(?:\s?[A-Za-z㎡%]{1,3})?)\s?[×✕]\s?(?=\d)/g, '$1 곱하기 ').replace(/(\d)\s?÷\s?(?=\d)/g, '$1 나누기 ').replace(/[ \t]*[×✕][ \t]*/g, ' ');
    // 돈: 크기(B·M·K), 범위(450-460), 나라별 점·쉼표, 당(/톤)
    s = s.replace(/(?<![A-Za-z])Rp\.\s?(?=\d)/g, 'Rp ').replace(DOT_BEFORE, (m, c, n) => c + n.replace(/\./g, '')).replace(DOT_AFTER, (m, n) => n.replace(/\./g, ''))
      .replace(EURO_DOT, (m, a, b, c, d) => (a || c) + (b || d).replace(/\./g, '')).replace(COMMA_DECIMAL, (m, c, a, b) => c + a + (+b ? `.${b.replace(/0$/, '')}` : ''))
      .replace(COMMA_BACK, (m, a, b) => a + (+b ? `.${b.replace(/0$/, '')}` : ''));
    const yen = CHINA.test(s) ? '위안' : '엔';
    s = s.replace(CASH, (m, c, a, ua, b, ub, ko, per, p) => {
      if (!ua && !ub && !b && !per) return m;
      const u = ub || ua, one = (n, k) => (k ? big(n, SCALE[k]) : n);
      const amount = (b ? `${one(a, ua || ub)}에서 ${one(b, u)}` : one(a, ua)) + (ko || '').trim();
      return josa(`${per ? `${UNITS[per] || per}당 ` : ''}${amount} ${c === '¥' ? yen : MONEY[c] || CODES[c]}`, p);
    });
    s = s.replace(INDIA, (m, a, n, u, z, p) => { const w = big(n, /^(?:라크|lakh)\s?(?:크로|cr)/.test(u) ? 12 : /^(?:라크|lakh)$/.test(u) ? 5 : 7) + (a || z ? ' 루피' : ''); return p ? josa(w, p) : w; });
    s = s.replace(SCALED, (m, n, u) => big(n, SCALE[u]));
    s = s.replace(SIGN_BACK, (m, n, c, p) => josa(`${n} ${MONEY[c]}`, p));
    // 숫자 말과 세는 말을 띄운다: 10만명 → 10만 명, 300여명 → 300여 명, 5만원씩 → 5만 원씩 (붙이면 F1이 뭉갰다)
    return s.replace(/(\d\s?[십백천만억조]+여?|\d여)(?=(?:명|개(?!월|국|사|년|소|항|교|층|조)|마리|건(?!설|물|강|축|의|전|조)|가구|곳|장(?!관|기|애|면)|채(?!권)|권|주(?!년|일|간|째)|톤|원|엔(?!진|드|터)|대(?=[를의는도만와씩로\s,.]|$)))/g, '$1 ');
  }

  function money(s) {
    const yen = CHINA.test(s) ? '위안' : '엔';
    // 돈 이름은 띄어 읽는다 (삼억 호주달러, 만 오천 동)
    const name = (c) => { const w = c === '¥' ? yen : c === '元' ? '위안' : c === '円' ? '엔' : c === 'đ' ? '동' : MONEY[c] || CODES[c]; return ` ${w}`; };
    s = s.replace(SIGN_RE, (m, c, n, u, p) => josa(`${n}${u || ''}${name(c)}`, p));
    s = s.replace(CODE_BEFORE, (m, c, n, u, p) => josa(`${n}${u || ''}${name(c)}`, p));
    return s.replace(CODE_AFTER, (m, n, u, c, p) => josa(`${n}${u || ''}${name(c)}`, p));
  }

  function sino4(n) {
    const d = String(n).padStart(4, '0');
    let out = '';
    for (let i = 0; i < 4; i++) {
      const k = +d[i];
      if (k) out += (k === 1 && i < 3 ? '' : DIG[k]) + ['천', '백', '십', ''][i];
    }
    return out;
  }

  // 한자어 수: 1234 → 천이백삼십사, 120000 → 십이만, 100000000 → 일억
  function sino(digits) {
    if (/^0\d/.test(digits) || digits.length > 16) return digits.split('').map((c) => DIG[c]).join(' ');
    if (/^0+$/.test(digits)) return '영';
    const parts = [];
    let n = digits;
    for (let i = 0; n.length; i++) {
      const g = +n.slice(-4);
      n = n.slice(0, -4);
      if (g) parts.unshift((g === 1 && i === 1 ? '' : sino4(g)) + ['', '만', '억', '조'][i]);
    }
    return parts.join(' ');
  }

  function nativeNum(n) {
    if (n === 20) return '스무';
    return N10[Math.floor(n / 10)] + N1[n % 10];
  }

  // 전각 숫자·기호와 한 글자 단위(㎞·㎏)를 보통 글자로. 가운뎃점 닮은 기호(ㆍ‧⋅･)도 ·로: '9‧11'을 '구 십일'로 읽었다 (2026-10-27)
  function plain(s) {
    return s.replace(/[０-９％～：＋－．]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0)).replace(/[∼〜]/g, '~')
      .replace(/㎞/g, 'km').replace(/㎏/g, 'kg').replace(/㎜/g, 'mm').replace(/㎝/g, 'cm').replace(/㏊/g, 'ha').replace(/㎾/g, 'kW').replace(/㎿/g, 'MW').replace(/[ㆍᆞ‧⋅・･∙•]/g, '·');
  }

  // 날짜 이름(5·18, 9·11)과 숫자·숫자(20·30대, 24·25일)를 가려 읽는다. '20·30대'를 '이십삼영대'로 읽었다 (2026-10-27)
  const EVENT_NOUN = '(?:부동산\\s?)?(?:테러|사태|사건|참사|운동|민주화운동|혁명|항쟁|민주항쟁|전쟁|선언|공동선언|합의|군사합의|대책|조치|총선|대선|지방선거|선거|정상회담|특별법|기념식|기념일|쿠데타|계엄|비상계엄|절(?![가-힣]{2})|만세운동)';
  const EVENT_SEP = new RegExp(`(?<![\\d.,/])([1-9]|1[0-2])\\s?[./,]\\s?(?=(?:[1-9]|[12]\\d|3[01])(?![\\d%.,])\\s?${EVENT_NOUN})`, 'g');
  const EVENT = /(?<![\d.])(\d{1,2})\s?·\s?(\d{1,2})(?!\d|\.\d)(?=(일(?!본|대|부|반|선|자)|월|년(?!대)|분기|학년|층|호선|대)?)/g;
  const RANGE_UNIT = /(?<![\d.,])(\d{1,4})\s*(?:~|-|에서\s?)(\d{1,4})\s?(개월|월|일|년|시|세|위|차|분기|학년|주|분|초|층|호|점|회|석|종|급)(?=[^가-힣]|$|에|의|은|는|이|가|을|를|도|만|까지|부터|께|쯤|경|간|씩|로)/g;
  const digits1 = (b) => b.split('').map((c) => DIG[c]).join('');
  // 숫자 말과 돈 단위 사이를 띄운다: 육십육억달러 → 육십육억 달러, 이천억원 → 이천억 원 (붙여 넘기면 F1이 숫자를 얼버무렸다, 주인 2026-11-23)
  function moneyGap(s) {
    return s.replace(/([일이삼사오육칠팔구십백천만억조])(달러|유로|위안|파운드|루피아|루피|바트|헤알|링깃|페소)/g, '$1 $2')
      .replace(/(?<!지)([십백천만억조])(원|엔)(?=[을를이가은는도만에의과와로,.\s]|으로|$)/g, '$1 $2');
  }

  function numbers(s) {
    s = prep(plain(s)).replace(/(?<![A-Za-z])No\.\s?(\d{1,3})(?![\d.])/g, '$1위') // 순위: No. 4 노터데임 → 사위 노터데임 (2026-11-09)
      // 긴급 전화번호는 한 자리씩: 119 → 일일구 (백십구로 읽었다, 2026-11-21).
      // 뒤에 신고·구조대 같은 말이 오거나, 신고 이야기인 문장에서 조사(에·로)·쉼표·끝이 올 때만 (114석·119조 원·112달러는 수)
      .replace(/(?<![\d,.-])(11[2-49]|911)(?![\d-]|[.,]\d)/g, (m, n, at, all) => {
        const rest = all.slice(at + m.length);
        const word = /^\s?(?:신고|구조|구급|소방|안전센터|상황실|종합상황|순찰|출동|대원)/.test(rest);
        const bare = /^(?:에서|에|으로|로)?(?:[\s,.)]|$)/.test(rest) && /신고|구조|구급|소방|경찰|긴급|출동|화재|응급|전화/.test(all);
        if (!word && !bare) return m;
        return m.split('').map((c) => DIG[c]).join('') + (/^[가-힣]/.test(rest) && !/^(?:에서|에|으로|로)/.test(rest) ? ' ' : '');
      })
      // 세대 묶음: 2030세대 → 이공삼공 세대 (이천삼십으로 읽었다, 2026-11-21). 뒤 숫자가 더 클 때만, 아파트 '1050세대 규모'는 수
      .replace(/(?<![\d,.])([1-9])0([1-9])0(?=\s?(?:세대(?!\s?(?:규모|입주|단지|아파트|주택|분양))|청년|남녀|직장인|표심))/g, (m, a, b) => (+b > +a ? `${DIG[a]}공${DIG[b]}공 ` : m))
      .replace(/코로나\s?-?19/g, '코로나 일구').replace(/(?<=[가-힣])-(?=\d{4}년)/g, ' ').replace(/영하\s?-(?=\d)/g, '영하 ').replace(/(\d)\s?a당/g, '$1아르당').replace(/시속\s?(\d[\d,.]*)\s?km\/h/g, '$1km/h');
    // 전화번호는 한 자리씩, 0은 '공', 묶음 사이는 쉼: 02-123-4567 → 공이, 일이삼, 사오육칠 (하이픈을 '에서'로 읽었다, 2026-11-23)
    s = s.replace(/(?<![\d-])(0\d{1,2})-(\d{3,4})-(\d{4})(?![\d-])/g, (m, a, b, c) => `${tel(a)}, ${tel(b)}, ${tel(c)}`)
      // 대표번호 1588-1234. 1950-1960년 같은 해 범위는 두지 않는다
      .replace(/(?<![\d-])(1[5-9]\d{2})-(\d{4})(?![\d-])(?!\s?(?:년|시즌|학년))/g, (m, a, b) => (+b > +a && +b - +a <= 100 ? m : `${tel(a)}, ${tel(b)}`))
      // 국번 없이 1345, 1330 관광통역안내전화 (1500건 전화 상담은 수)
      .replace(/(국번\s?없이\s?)(\d{3,4})(?![\d,.])/g, (m, a, b) => a + tel(b))
      .replace(/(?<![\d,.-])(1\d{3})(?![\d,.-])(?=(?:번|으로|로)?\s?[가-힣]*(?:전화|콜센터|상담센터|헬프라인)(?![가-힣]))/g, (m, a) => tel(a))
      // 모델명: 보잉 737 → 칠삼칠, 아이오닉 5·폴드7 → 아이오닉 파이브·폴드 세븐
      .replace(/(보잉|Boeing)\s?(7\d7)(?!\d)/g, (m, a, b) => `${a} ${digits1(b)}`)
      .replace(/(아이오닉|폴드|플립)\s?([1-9])(?![\d.,]\d|\d)/g, (m, a, b) => `${a} ${EN[b]}`)
      .replace(/(\d)시(?=\d)/g, '$1시 '); // 9시30분 → 9시 30분
    // 오늘(2026-11-26) 원고 점검: 줄임말·띄어쓰기·해외 단위·읽지 않을 번호
    s = s.replace(/(?<=[가-힣])지법(?=[^가-힣]|$|[은는이가을를의에도과와로])/g, '지방법원').replace(/(?<=[가-힣])고법(?=[^가-힣]|$|[은는이가을를의에도과와로])/g, '고등법원') // 엔진이 '지뻡'으로 읽었다
      .replace(/(^|[\s,(])러(?=\s|,|$|군|측|정부|외무부|국방부|대통령|산\s)/g, '$1러시아').replace(/우크라(?!이)/g, '우크라이나') // 러 도발, 우크라 접경
      .replace(/(하루|이틀|사흘|나흘|닷새|열흘|보름|\d+\s?(?:년|개월|일|주|시간|분))만에/g, '$1 만에').replace(/(다음|이번)달(?![가-힣])/g, '$1 달') // 하루 만에, 다음 달
      .replace(/(?:,\s*)?(?<![\d,.])\d{9,}(?![\d,.])/g, '') // 채용 공고 번호 같은 긴 일련번호는 읽지 않는다
      .replace(/(\d+(?:\.\d+)?)p(?![A-Za-z0-9])/g, (m, n, at, all) => (/영국|파운드|£|펜스/.test(all) ? `${n} 펜스` : m)); // 43.5p (영국 이야기일 때만)
    // 5·18, 6·25, 10·15 대책처럼 날짜로 이름 붙인 일은 오일팔, 육이오, 십일오로
    s = s.replace(EVENT_SEP, '$1·'); // 9.11 테러, 9/11 테러, 9,11 테러 → 9·11 (뒤에 사건 이름이 있을 때만)
    s = s.replace(EVENT, (m, a, b, unit, at, all) => {
      const A = +a, B = +b, rest = all.slice(at + m.length);
      // 9·11은 미국 사람이 부르는 대로 (주인 2026-12-31). 우리나라 9·11 대책은 구일일
      if (A === 9 && B === 11 && !unit && !/^\s?(?:부동산|대책|조치|합의|선언|총선)/.test(rest)) return `나인 일레븐${/^[가-힣]/.test(rest) && !/^(?:은|는|이|가|을|를|의|에|로|과|와|도|에서|부터|까지|으로)(?![가-힣])/.test(rest) ? ' ' : ''}`;
      if (unit && (A >= 10 || B >= 10)) { // 둘 다 한 자리면 지금처럼 이어 읽는다 (1·2위 일이위, 3·4분기 삼사분기)
        if (unit === '대') {
          if (A % 10 || B % 10) return sino(a) + digits1(b); // 10·15대책 같은 이름은 사건 읽기
          return B === A + 10 ? DIG[A / 10] + DIG[B / 10] + '십' : `${sino(a)} ${sino(b)}`; // 20·30대 이삼십대, 20·40대 이십 사십대
        }
        return `${sino(a)} ${sino(b)}`; // 24·25일 이십사 이십오일, 11·12월 십일 십이월
      }
      if (A === 0 || B === 0 || A > 12 || B > 31) return m; // 날짜가 아니면 그대로 (기호 규칙이 띄어 읽는다)
      if (A >= 10 && B < 10) return `${sino(a)} ${DIG[B]}${/^(?:회의|사태|계엄|비상|내란|사건|담화|쿠데타)/.test(rest) ? ' ' : ''}`; // 12·3 십이 삼: 붙이면 123처럼 들린다. 12·3회의는 삼회의가 되지 않게 띈다
      return sino(a) + (B % 10 === 0 || (A === 12 && B === 12) ? sino(b) : digits1(b)); // 5·18 오일팔, 4·10 사십, 12·12 십이십이
    });
    s = s.replace(PRE_BIG, (m, n, u) => `${PRE[u]} ${n} ${UNITS[u]}`); // 하루 200만 배럴: 앞에 붙는 말은 숫자 전체 앞에
    // 480만 t, 132만ha처럼 만·억 뒤의 단위
    s = s.replace(new RegExp(`(\\d[만억조천])\\s?(${UNIT})(?![A-Za-z])`, 'g'), (m, n, u) => `${n} ${UNITS[u]}`);
    s = s.replace(PER, (m, a, u) => `${UNITS[u] || u}당 ${a.trim()}`);
    // 2만6224처럼 만·억·조 뒤에 바로 숫자: 띄워서 '이만 육천이백이십사'로 (붙여 넘기면 F1이 단위 글자를 빼먹고 '육이이사'로 읽었다, 2026-10-21)
    s = s.replace(/(\d)([만억조])(?=\d)/g, '$1$2 ');
    s = s.replace(/(\d{4})\s?[.\-/]\s?(\d{1,2})\s?[.\-/]\s?(\d{1,2})(?!\d)\.?/g, '$1년 $2월 $3일');
    s = s.replace(/(?<![\d:])([01]?\d|2[0-4]):([0-5]\d)(?![\d:])/g, (m, h, mm) => `${+h}시${+mm ? ` ${+mm}분` : ''}`);
    s = money(s);
    s = s.replace(/(?<![^\s(])\+(?=\d)/g, '플러스 ').replace(/±\s?(?=\d)/g, '플러스마이너스 ');
    s = s.replace(/([1-4])\/4\s?분기/g, '$1분기').replace(/(?<![\d/.])(\d{1,3})\/(\d{1,3})(?![\d/])/g, (m, a, b) => `${b}분의 ${a}`).replace(FRACTION_JOSA, (m, b, a, p) => `${b}분의 ${josa(sino(a), p)}`);
    s = s.replace(RANGE, (m, a, b, sp, c) => (+b === +a + 1 && ROUGH[a] ? `${ROUGH[a]}${sp}${c}` : `${a}${sp}${c}에서 ${b}${sp}${c}`));
    s = s.replace(RANGE_UNIT, '$1$3에서 $2$3'); // 3~4월 삼월에서 사월: 앞 숫자의 단위가 빠져 '삼에서 사월'로 들렸다 (2026-10-27)
    // 경기 점수: 31-24로 꺾었다 → 삼십일 대 이십사로 ('에서'로 읽어 범위처럼 들렸다, 2026-11-09)
    s = s.replace(/(?<![\d.-])(\d{1,3})-(\d{1,3})(?=\s?(?:으로|로)?\s?(?:꺾|이기|이겨|이겼|승리|패배|패했|졌|제압|눌|격파|대파|완파|역전|따돌|비기|비겼|앞서|뒤졌|리드))/g, '$1 대 $2');
    s = s.replace(/(\d)\s*~\s*(?=\d)/g, '$1에서 ').replace(/(\d)-(?=\d)/g, '$1에서 ').replace(/(\d)\s?:\s?(?=\d)/g, '$1 대 ');
    return moneyGap(s.replace(NUM, (m, minus, int, frac, unit, at, all) => {
      const digits = int.replace(/,/g, '');
      const rest = all.slice(at + m.length);
      const n = Number(digits);
      const bare = !minus && !frac && !unit && !/,/.test(int) && !/제\s?$/.test(all.slice(Math.max(0, at - 2), at));
      if (bare && n >= 1 && n <= 99) {
        if (/^\s?번째/.test(rest)) return n === 1 ? '첫 ' : `${nativeNum(n)} `;
        if (/^\s?달(?!러)/.test(rest) && (n === 3 || n === 4)) return n === 3 ? '석 ' : '넉 ';
        if (NATIVE.test(rest) && !(n > 20 && /^\s?시간/.test(rest)) && !(n > 10 && /^\s?배/.test(rest)) && !(n > 20 && /^\s?(?:건|농가|골|편|발)/.test(rest))) return `${nativeNum(n)} `; // 스물네 시간보다 이십사 시간
        if (n % 10 && DAE.test(rest)) return `${nativeNum(n)} `;
        if (n <= 12 && CLOCK.test(rest)) return `${nativeNum(n)} `;
      }
      if (bare && /^월/.test(rest) && (n === 6 || n === 10)) return n === 6 ? '유' : '시';
      if (bare && n === 1 && /^[십백천만]/.test(rest)) return '';
      let out = sino(digits);
      if (frac) frac = frac.replace(/0+$/, '') || '0'; // 93.60달러 → 구십삼쩜육
      if (frac) out += `쩜${frac.split('').map((c) => DIG[c]).join('')}`;
      if (minus) out = `${/[℃°]/.test(unit || '') ? '영하' : '마이너스'} ${out}`;
      if (unit === 'km/h') out = `시속 ${out}`;
      if (unit === 'm/s') out = `초속 ${out}`;
      if (PRE[unit]) out = `${PRE[unit]} ${out}`;
      if (unit) out += ` ${UNITS[unit]}`;
      else if (SPACE_BEFORE.test(rest) || (n >= 100 && DAE.test(rest))) out += ' '; // 백 명, 육천이백이십사 명: 숫자 말과 세는 말을 띄운다
      if (/^일이/.test(rest) && /일$/.test(out)) out += '\u2060'; // 1일이었다: '일일이[일리리]' 규칙에 걸리지 않게 (say가 지운다)
      return out;
    }));
  }

  // 읽지 않을 기호: 따옴표·꺾쇠는 지우고, 괄호·말줄임·빗금·가운뎃점·글머리표(▲■●)는 잠깐 쉬고, &는 '앤', ↑↓는 상승·하락
  function symbols(s) {
    // 괄호 뒤에 조사가 붙으면 괄호째 지운다(조사만 떨어져 들렸다), 큰따옴표 인용 앞은 쉰다, 짧은 가운뎃점 나열은 붙이거나 띄운다 (2026-10-27)
    s = s.replace(/[ \t]*\([^()]{1,30}\)(?=(?:은|는|이|가|을|를|의|에서|에|으로|로|과|와|도|만)(?![가-힣]))/g, ''); // 쌀값(80kg 기준)은 → 쌀값은
    s = s.replace(/([^\s"“(,])(?<!이른바|소위|일명|이름하여)[ \t]+["“](?=[^"“”]{12,}["”](?!는|란|라는|이라는|이란|던))/g, '$1, '); // 이 회장은 "…" → 이 회장은, …
    s = s.replace(/["”](이?라며|며|면서|라면서|고)[ \t]+["“]/g, '$1, '); // …있다"며 "냄새… → 있다며, 냄새
    s = s.replace(/([가-힣]+)((?:[ \t]*·[ \t]*[가-힣]+)+)(?=([ \t]+[가-힣]+)?)/g, (m, first, rest, next) => {
      const items = [first, ...rest.split('·').slice(1).map((x) => x.trim())];
      if (items.slice(0, -1).every((x) => x.length === 1)) return items.join(''); // 한·미·일 한미일, 농·축협 농축협
      const last = items[items.length - 1].replace(/의$/, '');
      if (items.length <= 3 && items.every((x) => x.length <= 4) && next && !/^[ \t]+(?:등|및|또는|가운데|중)$/.test(next)
        && !/(?:은|는|이|가|을|를|에|와|과|도|만|로|서|지|터)$/.test(last)) return items.join(' '); // 법적·제도적 걸림돌, 기후·에너지·환경 부처
      return m; // 나열(조사가 붙거나 '등'이 뒤따름)·긴 나열은 지금처럼 쉼표
    });
    s = s.replace(/(?<=\S)[ \t]*~[ \t]*(?=\S)/g, '에서 '); // 서울~부산 서울에서 부산
    s = s.replace(/(^|[ \t])#[^\s#]+/g, '$1'); // 해시태그(#shorts)는 읽지 않는다 (2026-11-26)
    s = s.replace(/(?<=\S)[ \t]+[-–—][ \t]+(?=\S)/g, ', '); // 띄어 쓴 줄표는 쉼: '뚝 - 머니투데이'가 한 문장처럼 붙어 들렸다 (2026-11-26)
    s = s.replace(/[“”"‘’'`「」『』《》〈〉<>\[\]【】※\u1100-\u11ff]/g, '').replace(/[()]/g, ', ').replace(/…|\.{2,}/g, ', ').replace(/[ \t]*[:：;][ \t]*/g, ', ');
    s = s.replace(/[ \t]*↑(?=[가-힣]{2})/g, ' 상승 ').replace(/[ \t]*↓(?=[가-힣]{2})/g, ' 하락 ').replace(/[ \t]*↑/g, ' 상승').replace(/[ \t]*↓/g, ' 하락').replace(/[▲▼△▽▶▷►◀◁◆◇■□●○◎★☆→←↔⇒⇨▸▪]/g, ', ').replace(/\b[vV][sS]\b\.?/g, ' 대 ');
    // 丨｜: 중국·대만 기사의 구분 기호도 쉼 (브이로그丨우루무치, 2026-11-27)
    s = s.replace(/[ \t]*[|/·丨｜][ \t]*/g, ', ').replace(/&/g, ' 앤 ').replace(/%/g, ' 퍼센트').replace(/[#*=^_~+@]/g, ' ').replace(/(?<=\S)[ \t]*-[ \t]*(?=\S)/g, ' ');
    s = s.replace(/[ \t]*,(?:[ \t]*,)*[ \t]*/g, ', ').replace(/,[ \t]*([.?!])/g, '$1').replace(/([?!])[ \t]*,/g, '$1').replace(/[ \t]{2,}/g, ' ').replace(/^[ \t,]+|[ \t,]+$/gm, '');
    return s;
  }

  const LATIN_ALL = (() => {
    const seen = new Set(LATIN.map((x) => x[0]));
    const out = [...LATIN];
    for (const [w, sound] of DICT_WORDS) if (!seen.has(w)) { seen.add(w); out.push([w, sound]); }
    for (const [u, sound, alone] of DICT_UNITS) if (alone && !seen.has(u)) { seen.add(u); out.push([u, sound]); } // kg당 → 킬로그램당
    return out.sort((a, b) => b[0].length - a[0].length);
  })();
  const LATIN_RES = LATIN_ALL.map(([w, sound]) => [new RegExp(`(?<![A-Za-z0-9À-ɏ])${escape(w)}(?![A-Za-z0-9À-ɏ]|[.-]\\d)${JOSA}`, 'g'), sound]);
  const spell = (w) => w.split('').map((c) => ABC[c.charCodeAt(0) - 65]).join('');
  const MODEL = new RegExp(`(?<![A-Za-z0-9À-ɏ])([A-Z]{1,3})-?(\\d{1,4}(?:\\.\\d)?)(?![\\d.,]\\d|\\d|[A-Za-z])${JOSA}`, 'g');
  // 모델명 숫자: 한 자리는 영어(EV9 이브이나인), 두세 자리는 한자어로 붙여(S25 에스이십오), 소수(GPT-6.2)·네 자리(FY2026)는 띄어서 (2026-11-27)
  const modelSound = (a, b) => {
    if (b.includes('.')) { const [i, f] = b.split('.'); return `${spell(a)} ${sino(i)}쩜${DIG[f]}`; }
    if (b.length === 1) return spell(a) + EN[b];
    return b.length >= 4 ? `${spell(a)} ${sino(b)}` : spell(a) + sino(b);
  };
  // 대문자로만 쓴 이름도 사전대로 (PETRONAS → Petronas 페트로나스). 여섯 글자 이상만: 다섯 글자까지는 약어라 낱자로 읽는다
  const DICT_LOWER = new Map();
  for (const [w, sound] of LATIN_ALL) if (!DICT_LOWER.has(w.toLowerCase())) DICT_LOWER.set(w.toLowerCase(), sound);
  const CAPS_WORD = new RegExp(`(?<![A-Za-z0-9À-ɏ])([A-Z]{6,})(?![A-Za-z0-9À-ɏ])${JOSA}`, 'g');
  // 나라 이름에 붙은 영문 약어는 띄어 읽는다: 미국FCC → 미국 FCC, 한국AI → 한국 AI (2026-11-26).
  // LG전자·MZ세대·KTX역·신한EZ처럼 한 낱말인 이름은 붙인 채로 둔다
  const COUNTRY_CAPS = /(미국|한국|중국|일본|영국|독일|프랑스|인도|베트남|러시아|대만|호주|캐나다|유럽|북한|태국|브라질|인도네시아|필리핀|말레이시아)([A-Z]{2,})(?![A-Za-z0-9])/g;
  function latin(s) {
    s = s.replace(COUNTRY_CAPS, '$1 $2')
      .replace(/(?<![A-Za-z])MiG-?(\d{1,3})(?!\d)/g, (m, n) => `미그${sino(n)}`).replace(/(?<![A-Za-z])Su-(\d{2})(?!\d)/g, (m, n) => `수호이${sino(n)}`); // 전투기
    for (const [re, sound] of LATIN_RES) s = s.replace(re, (m, j) => josa(sound, j));
    s = s.replace(CAPS_WORD, (m, w, j) => (DICT_LOWER.has(w.toLowerCase()) ? josa(DICT_LOWER.get(w.toLowerCase()), j) : m));
    // 사전에 없는 영문+숫자 모델명: 낱자 + 한 자리는 영어 숫자, 두 자리 이상은 한자어 (S25 에스이십오, EV9 이브이나인, U-20 유이십, 2026-11-23)
    // 조류인플루엔자 H5형은 사전의 H5N1(에이치오엔일)처럼 우리말 숫자로
    s = s.replace(/(?<![A-Za-z0-9])H(\d{1,2})(?=형)/g, (m, a) => `에이치${sino(a)}`);
    s = s.replace(MODEL, (m, a, b, j) => josa(modelSound(a, b), j));
    // 그래도 영문에 붙어 남은 숫자: 9X 구 엑스, i77854 아이 칠칠팔오사 (숫자가 그대로 넘어가면 엔진마다 다르게 읽었다, 2026-12-31)
    s = s.replace(/(?<![A-Za-z\d.,])(\d{1,4})([a-z])(?![A-Za-z\d])/g, (m, d, c) => sino(d) + spell(c.toUpperCase())); // 픽셀 9a 구에이
    s = s.replace(/(?<![\d.,])\d+(?=[A-Za-z])/g, (d) => `${d.length > 4 ? digits1(d) : sino(d)} `).replace(/([A-Za-z])-?(\d+)/g, (m, a, d) => `${a} ${d.length > 3 ? digits1(d) : sino(d)}`);
    s = s.replace(/(?<![A-Za-z0-9])((?:[A-Z]\.){2,}[A-Z]?)(?![A-Za-z])/g, (m) => spell(m.replace(/\./g, ''))); // B.C., A.W. → 비씨, 에이더블유
    s = s.replace(/(?<![A-Za-z0-9])([A-Z]{1,3})\s?&\s?([A-Z]{1,3})(?![A-Za-z])/g, (m, a, b) => `${spell(a)}앤${spell(b)}`); // R&D, S&P, AT&T
    s = s.replace(/(?<![A-Za-z0-9À-ɏ])[A-Z]{2,5}(?![A-Za-z0-9À-ɏ])(?!-\d)/g, spell); // 사전에 없는 대문자 약어는 낱자로 (USDA가 영문 그대로 남았다, 2026-10-26)
    return s.replace(/(?<![A-Za-z0-9À-ɏ])[A-Z](?=-?[가-힣]|[^A-Za-z0-9À-ɏ]|$)/g, spell); // A씨, K-푸드, Z세대, 홀로 선 X·J
  }

  // english: 다국어 음성용. 영문(NATO·AI·R&D)을 우리말 소리로 바꾸지 않고 그대로 두어 음성이 미국식 영어로 읽게 한다
  function say(text, opts = {}) {
    if (!text) return text;
    const s = numbers(opts.english ? text : text.replace(/([가-힣])\s?\(([A-Za-z][A-Za-z0-9 .,'&+-]*)\)/g, '$1'));
    const en = opts.english ? s.replace(/([A-Za-z])\s?&\s?(?=[A-Za-z])/g, '$1 and ') : latin(s);
    return pauses(stations(adnominal(words(symbols(en)).replace(/\u2060/g, ''))));
  }

  return { VERSION, say, tense, numbers, symbols, latin };
});
