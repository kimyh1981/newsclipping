package io.github.kimyh1981.newsclipping;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 소리 내어 읽기 전에 글을 '들리는 대로' 고친다 (표준 발음법의 경음화·ㄴ첨가와 띄어 읽기 쉼).
 * js/pron.js와 같은 규칙이고, tests/fixtures/pron.json으로 두 쪽 결과를 맞춰 본다. 자막은 그대로, 소리에만 쓴다.
 */
final class Pron {
    private Pron() {}

    /** js/pron.js의 WORDS와 같은 표: {쓴 글, 소리, 뒤에 오면 바꾸지 않는 말} */
    private static final String[][] WORDS = {
        {"대가", "대까", "의|들"}, {"주가", "주까", ""}, {"물가", "물까", ""}, {"유가", "유까", "족|증"}, {"원가", "원까", "량"}, {"단가", "단까", ""},
        {"정가", "정까", ""}, {"평가", "평까", ""}, {"저가", "저까", ""}, {"고가", "고까", "도로|차도"}, {"시가총액", "시까총액", ""}, {"분양가", "분양까", ""},
        {"공시가", "공시까", ""}, {"매매가", "매매까", ""}, {"거래가", "거래까", "격"}, {"실거래가", "실거래까", "격"}, {"판매가", "판매까", "격"}, {"공급가", "공급까", "격"},
        {"낙찰가", "낙찰까", ""}, {"사건", "사껀", ""}, {"조건", "조껀", ""}, {"요건", "요껀", ""}, {"안건", "안껀", ""}, {"여건", "여껀", ""},
        {"인건비", "인껀비", ""}, {"건수", "건쑤", ""}, {"점수", "점쑤", ""}, {"개수", "개쑤", ""}, {"성과", "성꽈", ""}, {"내과", "내꽈", ""},
        {"외과", "외꽈", ""}, {"안과", "안꽈", "\\s*밖"}, {"치과", "치꽈", ""}, {"장점", "장쩜", ""}, {"단점", "단쩜", ""}, {"초점", "초쩜", ""},
        {"쟁점", "쟁쩜", ""}, {"관점", "관쩜", ""}, {"요점", "요쩜", ""}, {"허점", "허쩜", ""}, {"시점", "시쩜", ""}, {"맹점", "맹쩜", ""},
        {"강점", "강쩜", "기"}, {"논점", "논쩜", ""}, {"결점", "결쩜", ""}, {"정점", "정쩜", ""}, {"기점", "기쩜", ""}, {"문제점", "문제쩜", ""},
        {"공통점", "공통쩜", ""}, {"차이점", "차이쩜", ""}, {"개선점", "개선쩜", ""}, {"한계점", "한계쩜", ""}, {"출발점", "출발쩜", ""}, {"교차점", "교차쩜", ""},
        {"글자", "글짜", ""}, {"문자", "문짜", ""}, {"한자", "한짜", "리"}, {"인기", "인끼", "척"}, {"일자리", "일짜리", ""}, {"갈등", "갈뜽", ""},
        {"발전", "발쩐", ""}, {"발생", "발쌩", ""}, {"발동", "발똥", ""}, {"출동", "출똥", ""}, {"출시", "출씨", ""}, {"출석", "출썩", ""},
        {"결정", "결쩡", ""}, {"결제", "결쩨", ""}, {"결산", "결싼", ""}, {"실적", "실쩍", ""}, {"실제", "실쩨", ""}, {"실시", "실씨", ""},
        {"실장", "실짱", ""}, {"일정", "일쩡", ""}, {"일시", "일씨", ""}, {"활동", "활똥", ""}, {"절실", "절씰", ""}, {"물질", "물찔", ""},
        {"열대", "열때", ""}, {"몰수", "몰쑤", ""}, {"절도", "절또", ""}, {"말살", "말쌀", ""}, {"열정", "열쩡", ""}, {"헌법", "헌뻡", ""},
        {"불법", "불뻡", ""}, {"위법", "위뻡", ""}, {"형법", "형뻡", ""}, {"민법", "민뻡", ""}, {"편법", "편뻡", ""}, {"탈법", "탈뻡", ""},
        {"상법", "상뻡", ""}, {"세법", "세뻡", ""}, {"문법", "문뻡", ""}, {"입법", "입뻡", ""}, {"수법", "수뻡", ""}, {"특별법", "특별뻡", ""},
        {"특검법", "특검뻡", ""}, {"재산세", "재산쎄", ""}, {"부가세", "부가쎄", ""}, {"종부세", "종부쎄", ""}, {"양도세", "양도쎄", ""}, {"법인세", "법인쎄", ""},
        {"증여세", "증여쎄", ""}, {"주민세", "주민쎄", ""}, {"신분증", "신분쯩", ""}, {"후유증", "후유쯩", ""}, {"우울증", "우울쯩", ""}, {"면허증", "면허쯩", ""},
        {"합병증", "합뼝쯩", ""}, {"감염증", "감염쯩", ""}, {"휘발유", "휘발류", ""}, {"식용유", "식용뉴", ""}, {"국민연금", "국민년금", ""}, {"색연필", "생년필", ""},
        {"한여름", "한녀름", ""}, {"담요", "담뇨", ""}, {"영업용", "영업뇽", ""}, {"일일이", "일리리", ""},
        {"산업용", "산업뇽", ""}, {"가정용", "가정뇽", ""}, {"상업용", "상업뇽", ""}, {"몇 월", "며둴", ""}, {"맛없", "마덥", ""}, {"겉옷", "거돋", ""}, {"헛웃음", "허두슴", ""}, {"값어치", "가버치", ""},
    };
    /** '세 대가 부딪쳤다'의 대가는 값 가(價)가 아니다: 고유어 수 바로 뒤의 '대'로 시작하는 말은 두지 않는다 */
    private static final String AFTER_COUNT = "(?<!(?:한|두|세|네|섯|곱|덟|홉|열|무|물|른|흔|쉰|순|든|십|백|천|십만|백만|천만))";
    private static final Pattern[] WORD_RES = new Pattern[WORDS.length];
    static {
        for (int i = 0; i < WORDS.length; i++) {
            WORD_RES[i] = Pattern.compile((WORDS[i][0].charAt(0) == '대' ? AFTER_COUNT : "") + "(^|[^가-힣])" + Pattern.quote(WORDS[i][0]) + (WORDS[i][2].isEmpty() ? "" : "(?!" + WORDS[i][2] + ")"));
        }
    }
    private static final Pattern ADNOMINAL = Pattern.compile("([가-힣]) (수|것|줄(?!이)|바)(?=[^가-힣]|$|[가도는밖조만을이은으에])");
    private static final Pattern STATION = Pattern.compile("([가-힣]{2,})역(?=[^가-힣]|$|에|으로|까지|앞|광장|사거리|인근|일대|부근|과|의|은|을|이|도)");
    private static final Pattern NOT_STATION = Pattern.compile("(지|영|구|권|해|수|무|방|검|통|번|징|용|병|공|노|배|광|현|반)$");
    private static final Pattern LEAD = Pattern.compile("^(그러나|하지만|그런데|그러면서|또한|한편|특히|다만|따라서|아울러|반면|게다가|결국|실제로|앞서|이에 따라|이와 함께|이에 대해)\\s+(?!,)");
    private static final Pattern LINK = Pattern.compile("(했고|됐고|였고|었고|았고|겠고|있고|없고|이고|하며|되며|이며|으며|었으며|였으며|했으며|면서|지만|는데|은데|으나|었으나|했으나|라며|다며)\\s");
    /** 특히·또한 같은 말 바로 뒤가 꾸미는 말이면 쉬지 않는다: '특히, 중요한 것은'은 말이 끊겼다 (2026-10-27) */
    private static final Pattern LEAD_SOFT = Pattern.compile("특히|또한|다만|결국|실제로|앞서");
    private static final Pattern ADN = Pattern.compile("[가-힣]*(?:한|은|는|인|된|던|운|른|린|진|난|할|될|울)");
    private static final Pattern SENTENCE = Pattern.compile("[^.?!]+[.?!]*");
    private static final Pattern ACCORDING = Pattern.compile("(에 따르면)\\s(?!,)");

    private static boolean syl(char c) { return c >= 0xac00 && c <= 0xd7a3; }
    private static int jong(char c) { return (c - 0xac00) % 28; }

    /** 첫소리 ㄱㄷㅂㅅㅈ을 ㄲㄸㅃㅆㅉ으로 */
    static String tense(String ch) {
        char c = ch.charAt(0);
        if (!syl(c)) return ch;
        int cho = (c - 0xac00) / 588;
        int to = cho == 0 ? 1 : cho == 3 ? 4 : cho == 7 ? 8 : cho == 9 ? 10 : cho == 12 ? 13 : -1;
        return to < 0 ? ch : String.valueOf((char) (c + (to - cho) * 588));
    }

    /** js/pron.js의 LATIN과 같은 표: 낱말처럼 읽는 로마자 약어와 상표·영어 낱말 {쓴 글, 소리} */
    private static final String[][] LATIN = {
        {"COVID-19", "코비드 일구"}, {"OPEC+", "오펙 플러스"}, {"K-POP", "케이팝"}, {"K-pop", "케이팝"}, {"Wi-Fi", "와이파이"}, {"WiFi", "와이파이"},
        {"ChatGPT", "챗지피티"}, {"OpenAI", "오픈에이아이"}, {"LiDAR", "라이다"}, {"REITs", "리츠"}, {"Nasdaq", "나스닥"}, {"NASA", "나사"},
        {"NATO", "나토"}, {"FIFA", "피파"}, {"UEFA", "유에파"}, {"UNESCO", "유네스코"}, {"UNICEF", "유니세프"}, {"OPEC", "오펙"},
        {"APEC", "에이펙"}, {"ASEAN", "아세안"}, {"NAFTA", "나프타"}, {"BRICS", "브릭스"}, {"QUAD", "쿼드"}, {"AUKUS", "오커스"},
        {"IPEF", "아이펙"}, {"RCEP", "알셉"}, {"THAAD", "사드"}, {"COP", "콥"}, {"CITES", "사이테스"}, {"NEOM", "네옴"},
        {"NIMBY", "님비"}, {"PIMFY", "핌피"}, {"AIDS", "에이즈"}, {"SARS", "사스"}, {"MERS", "메르스"}, {"COVID", "코비드"},
        {"NASDAQ", "나스닥"}, {"KOSPI", "코스피"}, {"KOSDAQ", "코스닥"}, {"KOTRA", "코트라"}, {"KOICA", "코이카"}, {"KORAIL", "코레일"},
        {"KEPCO", "켑코"}, {"KOGAS", "코가스"}, {"POSCO", "포스코"}, {"KAIST", "카이스트"}, {"POSTECH", "포스텍"}, {"UNIST", "유니스트"},
        {"DGIST", "디지스트"}, {"GIST", "지스트"}, {"KIST", "키스트"}, {"KAI", "카이"}, {"HYBE", "하이브"},
        // 낱말로 읽는 회사·브랜드 이름 (KIA는 기아, 2026-10-18)
        {"KIA", "기아"}, {"HYUNDAI", "현대"}, {"SAMSUNG", "삼성"}, {"LOTTE", "롯데"}, {"HANWHA", "한화"}, {"DAEWOO", "대우"}, {"KOREA", "코리아"}, {"NVIDIA", "엔비디아"}, {"TESLA", "테슬라"}, {"INTEL", "인텔"}, {"IKEA", "이케아"}, {"LEGO", "레고"}, {"META", "메타"}, {"UBER", "우버"}, {"NIKE", "나이키"}, {"ADIDAS", "아디다스"}, {"ZARA", "자라"}, {"DISNEY", "디즈니"}, {"TOYOTA", "도요타"}, {"HONDA", "혼다"}, {"NISSAN", "닛산"}, {"AUDI", "아우디"}, {"VOLVO", "볼보"}, {"FORD", "포드"}, {"JEEP", "지프"}, {"SONY", "소니"}, {"NAVER", "네이버"},
        {"KAKAO", "카카오"}, {"OLED", "올레드"}, {"AMOLED", "아몰레드"}, {"DRAM", "디램"}, {"SRAM", "에스램"}, {"NAND", "낸드"},
        {"RAM", "램"}, {"ROM", "롬"}, {"LAN", "랜"}, {"PIN", "핀"}, {"ARM", "암"}, {"SPAC", "스팩"},
        {"REIT", "리츠"}, {"ADAS", "에이다스"}, {"SWIFT", "스위프트"}, {"NEET", "니트"}, {"EZ", "이지"}, {"YOLO", "욜로"}, {"FOMO", "포모"},
        {"VS", "대"}, {"POP", "팝"}, {"NEWS", "뉴스"}, {"SHOW", "쇼"}, {"LIVE", "라이브"}, {"BEST", "베스트"},
        {"NEW", "뉴"}, {"TOP", "톱"}, {"PLUS", "플러스"}, {"PRO", "프로"}, {"MAX", "맥스"}, {"ULTRA", "울트라"},
        {"FOLD", "폴드"}, {"FLIP", "플립"}, {"MINI", "미니"}, {"AIR", "에어"}, {"PAY", "페이"}, {"NO", "노"},
        {"ON", "온"}, {"OFF", "오프"}, {"KING", "킹"}, {"STAR", "스타"}, {"BANK", "뱅크"}, {"ONE", "원"},
        {"GO", "고"}, {"UP", "업"}, {"YES", "예스"}, {"HOT", "핫"}, {"BIG", "빅"}, {"EDGE", "엣지"},
        {"2D", "투디"}, {"3D", "쓰리디"}, {"4D", "포디"}, {"3G", "쓰리지"}, {"4G", "포지"}, {"5G", "파이브지"},
        {"6G", "식스지"}, {"4K", "포케이"}, {"8K", "에잇케이"}, {"G2", "지투"}, {"G7", "지세븐"}, {"G8", "지에잇"},
        {"G20", "지이십"},
    };
    /** 알파벳 이름 (C 씨, R 알, Z 제트) */
    private static final String[] ABC = {"에이", "비", "씨", "디", "이", "에프", "지", "에이치", "아이", "제이", "케이", "엘", "엠", "엔", "오", "피", "큐", "알", "에스", "티", "유", "브이", "더블유", "엑스", "와이", "제트"};
    // 최근 10년 신문·방송에 자주 나온 영문 약어·이름·단위 (js/pron.js와 같은 사전)
    // <사전: data/pron-dict.json에서 tools/pron-dict.js가 만든다. 손으로 고치지 말 것>
    private static final String[] DICT_WORDS_SRC = {
        "Mato Grosso do Sul\t마투그로수두술\nNakhon Ratchasima\t나콘랏차시마\nRio Grande do Sul\t히우그란지두술\nChampions League\t챔피언스리그\nCiudad de México\t멕시코\nDutch Fertilizer\t더치 퍼틸라이저\nKyiv Independent\t키이우 인디펜던트\nUbon Ratchathani\t우본랏차타니\nGlobalFoundries\t글로벌파운드리스\nMassey Ferguson\t매시 퍼거슨\nPham Minh Chinh\t팜 민 찐\nPhạm Minh Chính\t팜 민 찐\nAndhra Pradesh\t안드라프라데시\nInner Mongolia\t네이멍구\nKVK-Sepahijala\t케이브이케이 세파히잘라\nMadhya Pradesh\t마디아프라데시\nPremier League\t프리미어리그\nRio de Janeiro\t리우데자네이루\nRosselkhozbank\t로스셀호스방크\nSanta Catarina\t산타카타리나\nSilicon Valley\t실리콘밸리\nAgriSolutions\t애그리솔루션스\nArcelorMittal\t아르셀로미탈\nBankman-Fried\t뱅크먼프리드\nBiostimulants\t바이오스티뮬런트\nBreakingviews\t브레이킹뷰스\nBuon Ma Thuot\t부온마투옷\nBuôn Ma Thuột\t부온마투옷\nDSM-Firmenich\t디에스엠 피르메니히\nDruckenmiller\t드러켄밀러\nLouis Dreyfus\t루이 드레퓌스\nMercedes-Benz\t메르세데스벤츠\nMicroStrategy\t마이크로스트래티지\nUttar Pradesh\t우타르프라데시\nbiostimulants\t바이오스티뮬런트\nvon der Leyen\t폰데어라이엔\nAbhiyan-Rabi\t아비얀 라비\nAgribusiness\t애그리비즈니스\nAgricultural\t애그리컬처럴\nBiostimulant\t바이오스티뮬런트\nBuenos Aires\t부에노스아이레스\nCharacter.AI\t캐릭터에이아이\nGLOBALG.A.P.\t글로벌갭\nGlobalG.A.P.\t글로벌갭\nGolden Globe\t골든글로브\nHeilongjiang\t헤이룽장\nHugging Face\t허깅페이스\nLai Ching-te\t라이칭더\nMinas Gerais\t미나스제라이스\nNippon Steel\t일본제철\nNovo Nordisk\t노보노디스크\nPetroVietnam\t페트로베트남\nSaudi Arabia\t사우디아라비아\nTechnologies\t테크놀로지스\nTokio Marine\t도쿄해상\nWestinghouse\t웨스팅하우스\nWorld Series\t월드시리즈\nbiostimulant\t바이오스티뮬런트\nAgriculture\t애그리컬처\nAntigravity\t안티그래비티\nAstraZeneca\t아스트라제네카\nBABYMONSTER\t베이비몬스터\nBelaruskali\t벨라루스칼리\nBeyond Meat\t비욘드미트\nBlue Origin\t블루오리진\nBridgestone\t브리지스톤\nBridgewater\t브리지워터\nBurevestnik\t부레베스트니크\nCapital One\t캐피털원\nCaterpillar\t캐터필러\nChina Daily\t차이나데일리\nCorporation\t코퍼레이션\nElectronics\t일렉트로닉스\nFERTILIZERS\t퍼틸라이저스\nFertilisers\t퍼틸라이저스\nFertilizers\t퍼틸라이저스\nGolden Dome\t골든돔\nGroundswell\t그라운드스웰\nGuadalajara\t과달라하라\nHo Chi Minh\t호찌민\nHyperliquid\t하이퍼리퀴드\nHồ Chí Minh\t호찌민\nKim Jong Un\t김정은\nKim Jong-un\t김정은\nKim Yo Jong\t김여정\nKim Yo-jong\t김여정\nKraft Heinz\t크래프트 하인즈\nLE SSERAFIM\t르세라핌\nLamborghini\t람보르기니\nMaharashtra\t마하라슈트라\nMato Grosso\t마투그로수\nMontpellier\t몽펠리에\nNetherlands\t네덜란드\nNew Holland\t뉴홀랜드\nPaetongtarn\t패통탄\nParalympics\t패럴림픽\nPhilippines\t필리핀\nPlayStation\t플레이스테이션\nReal Madrid\t레알 마드리드\nSuper Micro\t슈퍼마이크로\nThai Nguyen\t타이응우옌\nThái Nguyên\t타이응우옌\nTrichoderma\t트리코더마\nTuyen Quang\t뚜옌꽝\nTuyên Quang\t뚜옌꽝\nWall Street\t월스트리트\nWest Bengal\t서벵골\nWhite House\t백악관\nXiaohongshu\t샤오훙수\nอุบลราชธานี\t우본랏차타니\nAl Jazeera\t알자지라\nAliExpress\t알리익스프레스\nBangladesh\t방글라데시\nBinh Duong\t빈즈엉\nBinh Phuoc\t빈프억\nBinh Thuan\t빈투언\nBlackstone\t블랙스톤\nBundesliga\t분데스리가\nBình Dương\t빈즈엉\nBình Phước\t빈프억\nBình Thuận\t빈투언\nCalifornia\t캘리포니아\nChangjiang\t창장\nChiang Mai\t치앙마이\nChiang Rai\t치앙라이\nCloudFlare\t클라우드플레어\nCloudflare\t클라우드플레어\nCoromandel\t코로만델\nCybertruck\t사이버트럭\nDatabricks\t데이터브릭스\nElevenLabs\t일레븐랩스\nElevenlabs\t일레븐랩스\nEnza Zaden\t엔자 자덴\nExxonMobil\t엑손모빌\nFertiglobe\t퍼티글로브\nFertilizer\t퍼틸라이저\nGreenpeace\t그린피스\nHyperCLOVA\t하이퍼클로바\nIvy League\t아이비리그\nJohn Deere\t존디어\nKalimantan\t칼리만탄\nKien Giang\t끼엔장\nKiên Giang\t끼엔장\nMastercard\t마스터카드\nMcDonald's\t맥도날드\nMidjourney\t미드저니\nNew Mexico\t뉴멕시코\nNinh Thuan\t닌투언\nNinh Thuận\t닌투언\nNotebookLM\t노트북엘엠",
        "Perplexity\t퍼플렉시티\nPezeshkian\t페제시키안\nPhosphates\t포스페이츠\nPrudential\t푸르덴셜\nQuang Binh\t꽝빈\nQuang Ngai\t꽝응아이\nQuang Ninh\t꽝닌\nQuảng Bình\t꽝빈\nQuảng Ngãi\t꽝응아이\nQuảng Ninh\t꽝닌\nRebellions\t리벨리온\nRijk Zwaan\t레이크 즈반\nRocket Lab\t로켓랩\nSalesforce\t세일즈포스\nServiceNow\t서비스나우\nSharkNinja\t샤크닌자\nSkullcandy\t스컬캔디\nSmithfield\t스미스필드\nSnapdragon\t스냅드래곤\nSquid Game\t오징어 게임\nStablecoin\t스테이블코인\nStarshield\t스타실드\nStellantis\t스텔란티스\nStrasbourg\t스트라스부르\nStray Kids\t스트레이 키즈\nSuper Bowl\t슈퍼볼\nSupermicro\t슈퍼마이크로\nTamil Nadu\t타밀나두\nTechCrunch\t테크크런치\nTerraPower\t테라파워\nTien Giang\t띠엔장\nTiền Giang\t띠엔장\nVolkswagen\t폭스바겐\nWashington\t워싱턴\nXi Jinping\t시진핑\nYogyakarta\t욕야카르타\nZuckerberg\t저커버그\nstablecoin\t스테이블코인\nนครราชสีมา\t나콘랏차시마\nAbenomics\t아베노믹스\nAccenture\t액센츄어\nAgriStack\t애그리스택\nAjinomoto\t아지노모토\nAlphaFold\t알파폴드\nAnthropic\t앤트로픽\nAntioquia\t안티오키아\nArgentina\t아르헨티나\nAustralia\t호주\nAvalanche\t아발란체\nBLACKPINK\t블랙핑크\nBac Giang\t박장\nBangalore\t벵갈루루\nBarcelona\t바르셀로나\nBengaluru\t벵갈루루\nBerkshire\t버크셔\nBillboard\t빌보드\nBinh Dinh\t빈딘\nBlackRock\t블랙록\nBlackpink\t블랙핑크\nBlackrock\t블랙록\nBlackwell\t블랙웰\nBloomberg\t블룸버그\nBluetooth\t블루투스\nBourgogne\t부르고뉴\nByteDance\t바이트댄스\nBình Định\t빈딘\nBắc Giang\t박장\nCROSSWORD\t크로스워드\nCambridge\t케임브리지\nCavendish\t캐번디시\nCelltrion\t셀트리온\nChainlink\t체인링크\nChallenge\t챌린지\nChangchun\t창춘\nChangpeng\t창펑\nChongqing\t충칭\nCitigroup\t씨티그룹\nCoca-Cola\t코카콜라\nCoreWeave\t코어위브\nDanantara\t다난타라\nDien Bien\t디엔비엔\nDong Thap\t동탑\nEconomist\t이코노미스트\nEurogroup\t유로그룹\nFairtrade\t페어트레이드\nFuriosaAI\t퓨리오사에이아이\nGLOBALGAP\t글로벌갭\nGelsinger\t겔싱어\nGeorgieva\t게오르기에바\nGlobalGAP\t글로벌갭\nGreenland\t그린란드\nGuangdong\t광둥\nGuangzhou\t광저우\nGuayaquil\t과야킬\nHai Duong\t하이즈엉\nHai Phong\t하이퐁\nHang Seng\t항셍\nHau Giang\t허우장\nHezbollah\t헤즈볼라\nHong Kong\t홍콩\nHyderabad\t하이데라바드\nHải Dương\t하이즈엉\nHải Phòng\t하이퐁\nHậu Giang\t허우장\nINDOPACOM\t인도페이콤\nIndonesia\t인도네시아\nInstacart\t인스타카트\nInstagram\t인스타그램\nInterview\t인터뷰\nIron Dome\t아이언돔\nJerusalem\t예루살렘\nK-content\t케이콘텐츠\nK-culture\t케이컬처\nKOSDAQ150\t코스닥백오십\nKagoshima\t가고시마\nKaohsiung\t가오슝\nKarnataka\t카르나타카\nKasetsart\t까셋삿\nKellanova\t켈라노바\nKhanh Hoa\t카인호아\nKhon Kaen\t콘깬\nKhánh Hoà\t카인호아\nKhánh Hòa\t카인호아\nLimagrain\t리마그레인\nLiverpool\t리버풀\nLululemon\t룰루레몬\nMarseille\t마르세유\nMasayoshi\t마사요시\nMichoacan\t미초아칸\nMichoacán\t미초아칸\nMicrosoft\t마이크로소프트\nMonterrey\t몬테레이\nNASDAQ100\t나스닥백\nNIKKEI225\t닛케이이백이십오\nNasdaq100\t나스닥백\nNetanyahu\t네타냐후\nNeuralink\t뉴럴링크\nNew Delhi\t뉴델리\nNew Glenn\t뉴글렌\nNew START\t뉴스타트\nNha Trang\t냐짱\nNikkei225\t닛케이이백이십오\nNinh Binh\t닌빈\nNinh Bình\t닌빈\nNormandie\t노르망디\nNovonesis\t노보네시스\nNovozymes\t노보자임스\nObamacare\t오바마케어\nPalembang\t팔렘방\nPanasonic\t파나소닉",
        "Paramount\t파라마운트\nParanagua\t파라나과\nParanaguá\t파라나과\nPertamina\t페르타미나\nPinduoduo\t핀둬둬\nPinterest\t핀터레스트\nPivot Bio\t피벗바이오\nPrinceton\t프린스턴\nPyongyang\t평양\nQuang Nam\t꽝남\nQuang Tri\t꽝찌\nQuảng Nam\t꽝남\nQuảng Trị\t꽝찌\nRajasthan\t라자스탄\nRamaphosa\t라마포사\nRamaswamy\t라마스와미\nRobinhood\t로빈후드\nRoscosmos\t로스코스모스\nSEVENTEEN\t세븐틴\nSao Paulo\t상파울루\nSheinbaum\t셰인바움\nSingapore\t싱가포르\nSnowflake\t스노플레이크\nSoc Trang\t속짱\nStarbucks\t스타벅스\nSutskever\t수츠케버\nSynaptics\t시냅틱스\nSão Paulo\t상파울루\nSóc Trăng\t속짱\nTelangana\t텔랑가나\nThai Binh\t타이빈\nThanh Hoa\t타인호아\nThanh Hoá\t타인호아\nThanh Hóa\t타인호아\nThái Bình\t타이빈\nTocantins\t토칸칭스\nTottenham\t토트넘\nVenezuela\t베네수엘라\nVinh Long\t빈롱\nVinh Phuc\t빈푹\nVnExpress\t브이엔익스프레스\nVĩnh Long\t빈롱\nVĩnh Phúc\t빈푹\nWikipedia\t위키피디아\nWimbledon\t윔블던\nWorldcoin\t월드코인\nZelenskyy\t젤렌스키\nZhengzhou\t정저우\nĐiện Biên\t디엔비엔\nĐồng Tháp\t동탑\nเชียงใหม่\t치앙마이\nAbhiyaan\t아비얀\nAfrikelp\t아프리켈프\nAgriFood\t애그리푸드\nAgriTech\t애그리테크\nAgritech\t애그리테크\nAgrotech\t애그로테크\nAirlines\t에어라인스\nAl-Qaeda\t알카에다\nAlbanese\t앨버니지\nAn Giang\t안장\nBac Lieu\t박리에우\nBac Ninh\t박닌\nBacillus\t바실러스\nBarclays\t바클레이스\nBarron's\t배런스\nBengkulu\t븡쿨루\nBessemer\t베세머\nBioPrime\t바이오프라임\nBioworks\t바이오웍스\nBordeaux\t보르도\nBrasilia\t브라질리아\nBrasília\t브라질리아\nBretagne\t브르타뉴\nBrittany\t브르타뉴\nBroadcom\t브로드컴\nBrussels\t브뤼셀\nBurgundy\t부르고뉴\nBạc Liêu\t박리에우\nBắc Ninh\t박닌\nCambodia\t캄보디아\nCao Bang\t까오방\nCao Bằng\t까오방\nCerebras\t세레브라스\nChanghua\t장화\nChangsha\t창사\nCoinbase\t코인베이스\nColorado\t콜로라도\nColumbia\t컬럼비아\nCovid-19\t코비드 일구\nCuritiba\t쿠리치바\nDak Nong\t닥농\nDeSantis\t디샌티스\nDeepMind\t딥마인드\nDeepSeek\t딥시크\nDeepmind\t딥마인드\nDeepseek\t딥시크\nDeloitte\t딜로이트\nDeutsche\t도이체\nDogecoin\t도지코인\nDong Nai\t동나이\nDongguan\t둥관\nDoorDash\t도어대시\nEricsson\t에릭슨\nEthereum\t이더리움\nEuroChem\t유로켐\nEuronext\t유로넥스트\nEurostat\t유로스타트\nEurozone\t유로존\nFacebook\t페이스북\nFidelity\t피델리티\nFireWire\t파이어와이어\nFonterra\t폰테라\nFoodTech\t푸드테크\nFoodtech\t푸드테크\nGlencore\t글렌코어\nGoolsbee\t굴스비\nGopinath\t고피나스\nGuardian\t가디언\nGuterres\t구테흐스\nHa Giang\t하장\nHaiphong\t하이퐁\nHangzhou\t항저우\nHassabis\t허사비스\nHathaway\t해서웨이\nHoa Binh\t호아빈\nHokkaido\t홋카이도\nHoldings\t홀딩스\nHolstein\t홀스타인\nHoà Bình\t호아빈\nHung Yen\t흥옌\nHà Giang\t하장\nHòa Bình\t호아빈\nHưng Yên\t흥옌\nIBOVESPA\t보베스파\nICAR-KVK\t아이씨에이알 케이브이케이\nINTERPOL\t인터폴\nInterpol\t인터폴\nJPMorgan\t제이피모건\nJen-Hsun\t젠슨\nK-beauty\t케이뷰티\nKOSPI200\t코스피이백\nKanazawa\t가나자와\nKashkari\t카시카리\nKeytruda\t키트루다\nKhamenei\t하메네이\nKing Gnu\t킹 누\nKiyosaki\t기요사키\nKuaishou\t콰이쇼우\nKumamoto\t구마모토",
        "Lactalis\t락탈리스\nLai Chau\t라이쩌우\nLai Châu\t라이쩌우\nLam Dong\t럼동\nLang Son\t랑선\nLe Monde\t르몽드\nLi Qiang\t리창\nLiaoning\t랴오닝\nLinkedIn\t링크드인\nLitecoin\t라이트코인\nLockheed\t록히드\nLâm Đồng\t럼동\nLạng Sơn\t랑선\nMERCOSUR\t메르코수르\nMahindra\t마힌드라\nMainichi\t마이니치\nMakassar\t마카사르\nMalaysia\t말레이시아\nMaranhao\t마라냥\nMaranhão\t마라냥\nMcDonald\t맥도날드\nMcKinsey\t맥킨지\nMedellin\t메데인\nMedellín\t메데인\nMedicaid\t메디케이드\nMedicare\t메디케어\nMedvedev\t메드베데프\nMercedes\t메르세데스\nMercosur\t메르코수르\nMianyang\t몐양\nMichelin\t미쉐린\nMondelez\t몬델리즈\nMonsanto\t몬산토\nMoonshot\t문샷\nMounjaro\t마운자로\nNakamoto\t나카모토\nNam Dinh\t남딘\nNam Định\t남딘\nNeocloud\t네오클라우드\nNet-Zero\t넷제로\nNew York\t뉴욕\nNewJeans\t뉴진스\nNewsweek\t뉴스위크\nNintendo\t닌텐도\nNormandy\t노르망디\nNorthrop\t노스롭\nNovartis\t노바티스\nOlympics\t올림픽\nOreshnik\t오레시니크\nPM-KISAN\t피엠키산\nPM-Kisan\t피엠키산\nPakistan\t파키스탄\nPalantir\t팔란티어\nParadeep\t파라딥\nPaxlovid\t팍스로비드\nPentagon\t펜타곤\nPershing\t퍼싱\nPetronas\t페트로나스\nPhosAgro\t포스아그로\nPhu Quoc\t푸꾸옥\nPhú Quốc\t푸꾸옥\nPingtung\t핑둥\nPolestar\t폴스타\nPolitico\t폴리티코\nPolkadot\t폴카닷\nProvence\t프로방스\nQualcomm\t퀄컴\nRaytheon\t레이시온\nReliance\t릴라이언스\nRobotaxi\t로보택시\nRondonia\t혼도니아\nRondônia\t혼도니아\nRoullier\t룰리에\nSKUAST-K\t스쿠아스트 케이\nSYNGENTA\t신젠타\nSantiago\t산티아고\nSarandos\t서랜도스\nScotland\t스코틀랜드\nSeedance\t시댄스\nSemarang\t스마랑\nShandong\t산둥\nShanghai\t상하이\nShenyang\t선양\nShenzhen\t선전\nShenzhou\t선저우\nShizuoka\t시즈오카\nSnapchat\t스냅챗\nSoftBank\t소프트뱅크\nSoftbank\t소프트뱅크\nSolidigm\t솔리다임\nStanford\t스탠퍼드\nStarlink\t스타링크\nStarship\t스타십\nSubianto\t수비안토\nSulawesi\t술라웨시\nSuleyman\t술레이만\nSumatera\t수마트라\nSurabaya\t수라바야\nSyngenta\t신젠타\nTaichung\t타이중\nTakaichi\t다카이치\nTay Ninh\t떠이닌\nTelegram\t텔레그램\nThailand\t태국\nTiangong\t톈궁\nTomahawk\t토마호크\nToulouse\t툴루즈\nTra Vinh\t짜빈\nTrà Vinh\t짜빈\nTuoi Tre\t뚜오이째\nTây Ninh\t떠이닌\nUnilever\t유니레버\nUralkali\t우랄칼리\nVN-Index\t브이엔지수\nValencia\t발렌시아\nVanguard\t뱅가드\nVentures\t벤처스\nViet Nam\t베트남\nVung Tau\t붕따우\nVũng Tàu\t붕따우\nWhatsApp\t왓츠앱\nXinjiang\t신장\nYangzhou\t양저우\nZaragoza\t사라고사\nZelensky\t젤렌스키\nZepbound\t젭바운드\nZhejiang\t저장\nnet-zero\t넷제로\nĐắk Nông\t닥농\nĐồng Nai\t동나이\nสุรินทร์\t수린\nเชียงราย\t치앙라이\nAFRICOM\t아프리콤\nAPR1400\t에이피알천사백\nARIRANG\t아리랑\nAbhiyan\t아비얀\nAcadian\t아카디안\nAirPods\t에어팟\nAlibaba\t알리바바\nAllianz\t알리안츠\nAlmeria\t알메리아\nAlmería\t알메리아\nAlphaGo\t알파고\nAmerica\t아메리카\nAndroid\t안드로이드\nApplied\t어플라이드\nArabica\t아라비카\nArnault\t아르노\nArsenal\t아스널\nArtemis\t아르테미스",
        "Bac Kan\t박깐\nBandung\t반둥\nBangkok\t방콕\nBaoying\t바오잉\nBeijing\t베이징\nBen Tre\t벤째\nBenioff\t베니오프\nBessent\t베선트\nBinance\t바이낸스\nBiobest\t바이오베스트\nBiochar\t바이오차\nBitcoin\t비트코인\nBithumb\t빗썸\nBovespa\t보베스파\nBritain\t영국\nBuffett\t버핏\nBắc Kạn\t박깐\nBến Tre\t벤째\nCARICOM\t카리콤\nCENTCOM\t센트콤\nCan Tho\t껀터\nCapital\t캐피털\nCardano\t카르다노\nCargill\t카길\nCarlyle\t칼라일\nCartier\t까르띠에\nCase IH\t케이스 아이에이치\nChambal\t참발\nChelsea\t첼시\nChengdu\t청두\nChennai\t첸나이\nChevron\t셰브론\nChiNext\t차이넥스트\nChouhan\t차우한\nCitadel\t시타델\nCoinone\t코인원\nComcast\t컴캐스트\nCopilot\t코파일럿\nCordoba\t코르도바\nCorteva\t코르테바\nCoupang\t쿠팡\nCórdoba\t코르도바\nCần Thơ\t껀터\nDa Nang\t다낭\nDaimler\t다임러\nDak Lak\t닥락\nDeckers\t데커스\nDiscord\t디스코드\nDisney+\t디즈니플러스\nDodgers\t다저스\nDonbass\t돈바스\nDropbox\t드롭박스\nENHYPEN\t엔하이픈\nEURATOM\t유라톰\nEUROPOL\t유로폴\nEl Nino\t엘니뇨\nEl Niño\t엘니뇨\nEllison\t엘리슨\nEmbraer\t엠브라에르\nEmbrapa\t엠브라파\nEngland\t잉글랜드\nEpstein\t엡스타인\nErdogan\t에르도안\nErdoğan\t에르도안\nEuropol\t유로폴\nFerrari\t페라리\nFortune\t포천\nFoxconn\t폭스콘\nFreddie\t프레디\nFrontex\t프론텍스\nFuriosa\t퓨리오사\nGLONASS\t글로나스\nGabbard\t개버드\nGartner\t가트너\nGazprom\t가스프롬\nGeneral\t제너럴\nGenesis\t제네시스\nGermany\t독일\nGia Lai\t잘라이\nGoldman\t골드만\nGrammys\t그래미\nGrumman\t그러먼\nGuangxi\t광시\nGuizhou\t구이저우\nGujarat\t구자라트\nHa Tinh\t하띤\nHankook\t한국\nHarvard\t하버드\nHaryana\t하리아나\nHassett\t해싯\nHegseth\t헤그세스\nHershey\t허쉬\nHitachi\t히타치\nHouthis\t후티\nHualien\t화롄\nHugging\t허깅\nHwasong\t화성\nHyundai\t현대\nHà Tĩnh\t하띤\nICRISAT\t이크리샛\nIberico\t이베리코\nInfosys\t인포시스\nInvesco\t인베스코\nJakarta\t자카르타\nJalisco\t할리스코\nJavelin\t재블린\nJiangsu\t장쑤\nJiangxi\t장시\nK-drama\t케이드라마\nKATSEYE\t캣츠아이\nKadyrov\t카디로프\nKellogg\t켈로그\nKennedy\t케네디\nKinzhal\t킨잘\nKishida\t기시다\nKolkata\t콜카타\nKomatsu\t고마쓰\nKon Tum\t꼰뚬\nKoppert\t코퍼트\nKremlin\t크렘린\nKrugman\t크루그먼\nKunming\t쿤밍\nLPDDR5X\t엘피디디알파이브엑스\nLa Nina\t라니냐\nLa Niña\t라니냐\nLagarde\t라가르드\nLampung\t람풍\nLao Cai\t라오까이\nLeavitt\t레빗\nLeqembi\t레켐비\nLong An\t롱안\nLutnick\t러트닉\nLào Cai\t라오까이\nMANPADS\t맨패즈\nMa'aden\t마덴\nMacBook\t맥북\nMachado\t마차도\nMamdani\t맘다니\nMarvell\t마벨\nMasters\t마스터스\nMeituan\t메이퇀\nMerauke\t메라우케\nMetLife\t메트라이프\nMiniMax\t미니맥스\nMistral\t미스트랄\nModerna\t모더나\nMoody's\t무디스\nMustafa\t무스타파\nMyanmar\t미얀마\nMê Kông\t메콩",
        "Nadella\t나델라\nNanjing\t난징\nNanning\t난닝\nNavalny\t나발니\nNavarro\t나바로\nNetZero\t넷제로\nNetflix\t넷플릭스\nNghe An\t응에안\nNghệ An\t응에안\nNigeria\t나이지리아\nNiigata\t니가타\nNingxia\t닝샤\nNon-GMO\t논 지엠오\nNordisk\t노디스크\nNuScale\t뉴스케일\nNutrien\t뉴트리엔\nOmicron\t오미크론\nOptimus\t옵티머스\nOzempic\t오젬픽\nPatriot\t패트리엇\nPattaya\t파타야\nPepsiCo\t펩시코\nPhilips\t필립스\nPhu Tho\t푸토\nPhu Yen\t푸옌\nPhú Thọ\t푸토\nPhú Yên\t푸옌\nPolygon\t폴리곤\nPony.ai\t포니에이아이\nPorsche\t포르쉐\nPrabowo\t프라보워\nQingdao\t칭다오\nQinghai\t칭하이\nRakuten\t라쿠텐\nRapidus\t라피더스\nRenault\t르노\nReuters\t로이터\nRevolut\t레볼루트\nRobusta\t로부스타\nRonaldo\t호날두\nRosario\t로사리오\nRosatom\t로사톰\nRosneft\t로스네프트\nRoubini\t루비니\nRoundup\t라운드업\nSamsung\t삼성\nSanDisk\t샌디스크\nSandisk\t샌디스크\nSankalp\t산칼프\nSchmidt\t슈미트\nSchumer\t슈머\nSemafor\t세마포\nSephora\t세포라\nSequoia\t세쿼이아\nSerie A\t세리에 아\nSevilla\t세비야\nSeville\t세비야\nShaanxi\t산시\nShivraj\t시브라지\nShopify\t쇼피파이\nSichuan\t쓰촨\nSiemens\t지멘스\nSinaloa\t시날로아\nSpotify\t스포티파이\nSputnik\t스푸트니크\nStarmer\t스타머\nSumatra\t수마트라\nSummers\t서머스\nSài Gòn\t사이공\nTP. HCM\t호찌민\nTaitung\t타이둥\nTaliban\t탈레반\nTamiflu\t타미플루\nTan Tra\t떤짜\nTencent\t텐센트\nThaiGAP\t타이갭\nTianjin\t톈진\nTiffany\t티파니\nToshiba\t도시바\nTrudeau\t트뤼도\nTsugaru\t쓰가루\nTsukuba\t쓰쿠바\nTân Trà\t떤짜\nTürkiye\t튀르키예\nUS Open\t유에스오픈\nUkraine\t우크라이나\nUnitree\t유니트리\nUpstage\t업스테이지\nVNINDEX\t브이엔지수\nValagro\t발라그로\nVariety\t버라이어티\nVietGAP\t비엣갭\nVietnam\t베트남\nVinFast\t빈패스트\nViterra\t비테라\nVuitton\t비통\nWalmart\t월마트\nWang Yi\t왕이\nWeather\t웨더\nWindows\t윈도\nWitkoff\t위트코프\nWorkday\t워크데이\nWozniak\t워즈니악\nYangtze\t창장강\nYankees\t양키스\nYen Bai\t옌바이\nYomiuri\t요미우리\nYouTube\t유튜브\nYoutube\t유튜브\nYên Bái\t옌바이\narabica\t아라비카\nbiochar\t바이오차\nbitcoin\t비트코인\niShares\t아이셰어즈\nnon-GMO\t논 지엠오\nrobusta\t로부스타\nĐà Nẵng\t다낭\nĐắk Lắc\t닥락\nĐắk Lắk\t닥락\nกรุงเทพ\t방콕\nขอนแก่น\t콘깬\nATACMS\t에이태큼스\nAbbott\t애보트\nAckman\t애크먼\nAdidas\t아디다스\nAfrica\t아프리카\nAgTech\t애그테크\nAgriSA\t애그리에스에이\nAgtech\t애그테크\nAirbnb\t에어비앤비\nAirbus\t에어버스\nAltman\t올트먼\nAmazon\t아마존\nAmodei\t아모데이\nAnutin\t아누틴\nApollo\t아폴로\nAramco\t아람코\nBRANDT\t브랜트\nBa Ria\t바리어\nBayern\t바이에른\nBerlin\t베를린\nBoeing\t보잉\nBogota\t보고타\nBogotá\t보고타\nBostic\t보스틱\nBowman\t보먼\nBrazil\t브라질\nBrexit\t브렉시트\nBà Rịa\t바리어\nC.Vale\t세발레",
        "CIMMYT\t심밋\nCITICS\t시틱스\nCRISPR\t크리스퍼\nCa Mau\t까마우\nCaixin\t차이신\nCanada\t캐나다\nCannes\t칸\nCarney\t카니\nCathie\t캐시\nChanel\t샤넬\nChiayi\t자이\nCircle\t서클\nClaude\t클로드\nCostco\t코스트코\nCramer\t크레이머\nCrimea\t크림반도\nCursor\t커서\nCà Mau\t까마우\nD-Wave\t디웨이브\nDALL-E\t달리\nDEFCON\t데프콘\nDa Lat\t달랏\nDalian\t다롄\nDanang\t다낭\nDanone\t다논\nDarfur\t다르푸르\nDisney\t디즈니\nDonald\t도널드\nDonbas\t돈바스\nDoosan\t두산\nDorsey\t도시\nDuPont\t듀폰\nEBITDA\t에비타\nECOWAS\t에코와스\nEXAONE\t엑사원\nEagles\t이글스\nEurope\t유럽\nEvonik\t에보닉\nExaone\t엑사원\nExynos\t엑시노스\nFalcon\t팰컨\nFannie\t패니\nFarage\t패라지\nForbes\t포브스\nFoshan\t포산\nFrance\t프랑스\nFujian\t푸젠\nFulvic\t풀빅\nFuzhou\t푸저우\nGPT-4o\t지피티포오\nGSOMIA\t지소미아\nGalaxy\t갤럭시\nGallup\t갤럽\nGemini\t제미나이\nGeneva\t제네바\nGiants\t자이언츠\nGilead\t길리어드\nGitHub\t깃허브\nGoogle\t구글\nGrammy\t그래미\nGrossi\t그로시\nGuilin\t구이린\nHANARO\t하나로\nHIMARS\t하이마스\nHa Nam\t하남\nHa Noi\t하노이\nHainan\t하이난\nHanwha\t한화\nHanwoo\t한우\nHarbin\t하얼빈\nHarris\t해리스\nHermes\t에르메스\nHermès\t에르메스\nHinton\t힌턴\nHopper\t호퍼\nHouthi\t후티\nHuawei\t화웨이\nHubble\t허블\nHà Nam\t하남\nHà Nội\t하노이\nIshiba\t이시바\nIsrael\t이스라엘\nJaguar\t재규어\nJensen\t젠슨\nJerome\t제롬\nJokowi\t조코위\nK-FOOD\t케이푸드\nK-Food\t케이푸드\nK-food\t케이푸드\nKG모빌리티\t케이지모빌리티\nKRX300\t케이알엑스삼백\nKUBOTA\t구보타\nKagawa\t가가와\nKanana\t카나나\nKelpak\t켈팍\nKerala\t케랄라\nKharif\t카리프\nKioxia\t키옥시아\nKlarna\t클라르나\nKorbit\t코빗\nKraken\t크라켄\nKrishi\t크리시\nKubota\t구보타\nKugler\t쿠글러\nKuiper\t카이퍼\nKuroda\t구로다\nLGBTQ+\t엘지비티큐플러스\nLPDDR5\t엘피디디알파이브\nLPDDR6\t엘피디디알식스\nLaLiga\t라리가\nLabubu\t라부부\nLavrov\t라브로프\nLe Pen\t르펜\nLeBron\t르브론\nLenovo\t레노버\nLondon\t런던\nLuckin\t루이싱\nMaaden\t마덴\nMacron\t마크롱\nMaduro\t마두로\nManila\t마닐라\nMarcos\t마르코스\nMartin\t마틴\nMekong\t메콩\nMeloni\t멜로니\nMexico\t멕시코\nMiG-29\t미그이십구\nMicron\t마이크론\nMizuho\t미즈호\nMorgan\t모건\nMosaic\t모자이크\nMoscow\t모스크바\nMotoGP\t모토지피\nMotors\t모터스\nMoutai\t마오타이\nMumbai\t뭄바이\nMurati\t무라티\nMurcia\t무르시아\nMéxico\t멕시코\nNASCAR\t나스카\nNIKKEI\t닛케이\nNantes\t낭트\nNantou\t난터우\nNapoli\t나폴리\nNestle\t네슬레\nNestlé\t네슬레\nNewsom\t뉴섬\nNguyen\t응우옌\nNguyễn\t응우옌\nNikkei\t닛케이",
        "Ningbo\t닝보\nNippon\t닛폰\nNissan\t닛산\nNomura\t노무라\nNscale\t엔스케일\nNufarm\t누팜\nNvidia\t엔비디아\nOdisha\t오디샤\nOhtani\t오타니\nOneWeb\t원웹\nOracle\t오라클\nOscars\t오스카\nOxford\t옥스퍼드\nPadres\t파드리스\nParana\t파라나\nParaná\t파라나\nPayPal\t페이팔\nPayPay\t페이페이\nPelosi\t펠로시\nPeskov\t페스코프\nPfizer\t화이자\nPhuket\t푸껫\nPichai\t피차이\nPowell\t파월\nPunjab\t펀자브\nRIMPAC\t림팩\nReddit\t레딧\nRennes\t렌\nRipple\t리플\nRivian\t리비안\nRussia\t러시아\nS&P500\t에스앤피오백\nSENSEX\t센섹스\nSKUAST\t스쿠아스트\nSaigon\t사이공\nSakata\t사카타\nSanofi\t사노피\nSantos\t산투스\nSanxin\t싼신\nSarmat\t사르마트\nSaylor\t세일러\nScholz\t숄츠\nSchwab\t슈왑\nSensex\t센섹스\nShahed\t샤헤드\nShanxi\t산시\nSinwar\t신와르\nSolana\t솔라나\nSon La\t선라\nSonnet\t소네트\nSonora\t소노라\nSpaceX\t스페이스엑스\nStripe\t스트라이프\nSubaru\t스바루\nSundar\t순다르\nSuzhou\t쑤저우\nSuzuki\t스즈키\nSơn La\t선라\nTP HCM\t호찌민\nTP.HCM\t호찌민\nTainan\t타이난\nTaipei\t타이베이\nTaiwan\t대만\nTarget\t타깃\nTaurus\t타우러스\nTedros\t테드로스\nTehran\t테헤란\nTether\t테더\nTikTok\t틱톡\nTiktok\t틱톡\nTinubu\t티누부\nTo Lam\t또 럼\nToyota\t도요타\nTurkey\t튀르키예\nTô Lâm\t또 럼\nUNAIDS\t유엔에이즈\nUNFCCC\t유엔에프씨씨씨\nUNIFIL\t유니필\nUniqlo\t유니클로\nUnited\t유나이티드\nUrumqi\t우루무치\nV-NAND\t브이낸드\nViksit\t빅싯\nVoices\t보이시스\nWagner\t바그너\nWaller\t월러\nWarner\t워너\nWarren\t워런\nWeekly\t위클리\nWegovy\t위고비\nWilmar\t윌마\nXiamen\t샤먼\nXiaomi\t샤오미\nXinhua\t신화통신\nYANMAR\t얀마\nYanmar\t얀마\nYellen\t옐런\nYonhap\t연합\nYouGov\t유고브\nYunlin\t윈린\nYunnan\t윈난\nfulvic\t풀빅\niPhone\t아이폰\nĐà Lạt\t달랏\nภูเก็ต\t푸껫\nอนุทิน\t아누틴\n49ers\t포티나이너스\nADAMA\t아다마\nAIPAC\t에이팩\nANZUS\t앤저스\nATEEZ\t에이티즈\nAWACS\t에이왁스\nAbbas\t아바스\nAcron\t아크론\nAdobe\t어도비\nAlexa\t알렉사\nAngus\t앵거스\nAnhui\t안후이\nAnwar\t안와르\nApple\t애플\nAsahi\t아사히\nAssam\t아삼\nAxios\t악시오스\nBAYER\t바이엘\nBahia\t바이아\nBaidu\t바이두\nBanga\t방가\nBarra\t바라\nBayer\t바이엘\nBezos\t베이조스\nBiden\t바이든\nBihar\t비하르\nBixby\t빅스비\nBondi\t본디\nBosch\t보쉬\nBunge\t번기\nBurry\t버리\nBusan\t부산\nBybit\t바이비트\nCADIZ\t차디즈\nCAR-T\t카티\nCELAC\t셀락\nCF100\t씨에프백\nCHIPS\t칩스\nCLAAS\t클라스\nCODEX\t코덱스\nCOFCO\t코프코\nCOFIX\t코픽스\nCOMEX\t코멕스\nCONAB\t코나브",
        "COP16\t콥십육\nCOP26\t콥이십육\nCOP27\t콥이십칠\nCOP28\t콥이십팔\nCOP29\t콥이십구\nCOP30\t콥삼십\nCOP31\t콥삼십일\nCOP32\t콥삼십이\nCOVAX\t코백스\nCanva\t캔바\nChase\t체이스\nChery\t체리\nChiba\t지바\nChina\t중국\nCisco\t시스코\nClaas\t클라스\nCodex\t코덱스\nConab\t코나브\nCovid\t코비드\nDARPA\t다르파\nDINKs\t딩크\nDaiso\t다이소\nDalat\t달랏\nDalio\t달리오\nDario\t다리오\nDavos\t다보스\nDeepX\t딥엑스\nDeere\t디어\nDelhi\t델리\nDemis\t데미스\nDepot\t디포\nDijon\t디종\nDimon\t다이먼\nDutch\t네덜란드\nEbola\t에볼라\nEgypt\t이집트\nEmart\t이마트\nEmmys\t에미\nExxon\t엑손\nF-15K\t에프십오케이\nF-35A\t에프삼십오에이\nFA-50\t에프에이오십\nFAANG\t팡\nFargo\t파고\nFendt\t펜트\nFigma\t피그마\nFitch\t피치\nGB200\t지비이백\nGB300\t지비삼백\nGDDR6\t지디디알식스\nGDDR7\t지디디알세븐\nGLP-1\t지엘피원\nGPT-4\t지피티포\nGPT-5\t지피티파이브\nGPT-6\t지피티식스\nGansu\t간쑤\nGates\t게이츠\nGeely\t지리\nGemma\t젬마\nGen Z\t젠지\nGenAI\t젠에이아이\nGmail\t지메일\nGoias\t고이아스\nGoiás\t고이아스\nGopax\t고팍스\nGreer\t그리어\nGroup\t그룹\nGucci\t구찌\nHACCP\t해썹\nHAMAS\t하마스\nHBM3E\t에이치비엠쓰리이\nHBM4E\t에이치비엠포이\nHaier\t하이얼\nHaifa\t하이파\nHaiku\t하이쿠\nHamas\t하마스\nHanoi\t하노이\nHebei\t허베이\nHefei\t허페이\nHenan\t허난\nHonda\t혼다\nHuang\t황\nHubei\t후베이\nHumic\t휴믹\nHunan\t후난\nHynix\t하이닉스\nICEYE\t아이스아이\nIELTS\t아이엘츠\nIFFCO\t이프코\nILLIT\t아일릿\nIRENA\t이레나\nIndia\t인도\nIntel\t인텔\nIpsos\t입소스\nIsaan\t이산\nItaly\t이탈리아\nJADIZ\t자디즈\nJambi\t잠비\nJamie\t제이미\nJapan\t일본\nJassy\t재시\nJilin\t지린\nJinan\t지난\nJogja\t욕야카르타\nJones\t존스\nK-ETS\t케이 이티에스\nK-GAP\t케이갭\nK-Pop\t케이팝\nKADIZ\t카디즈\nKAMAZ\t카마즈\nKF-16\t케이에프십육\nKF-21\t케이에프이십일\nKODEX\t코덱스\nKOSEF\t코세프\nKSTAR\t케이스타\nKakao\t카카오\nKenya\t케냐\nKisan\t키산\nKling\t클링\nKochi\t고치\nKorea\t코리아\nKurly\t컬리\nKursk\t쿠르스크\nKyodo\t교도\nKyoto\t교토\nL-SAM\t엘샘\nLASER\t레이저\nLIBOR\t리보\nLIDAR\t라이다\nLarry\t래리\nLeCun\t르쿤\nLexus\t렉서스\nLhasa\t라싸\nLibor\t리보\nLidar\t라이다\nLille\t릴\nLilly\t릴리\nLlama\t라마\nLotte\t롯데\nLouis\t루이\nLucid\t루시드\nM-SAM\t엠샘\nMATIF\t마티프\nManus\t마누스\nMazda\t마쓰다\nMedan\t메단\nMerck\t머크\nMessi\t메시\nMicro\t마이크로\nMidea\t메이디",
        "Milei\t밀레이\nMiran\t마이런\nMixue\t미쉐\nNIFTY\t니프티\nNK603\t엔케이육공삼\nNORAD\t노라드\nNYMEX\t나이멕스\nNaver\t네이버\nNifty\t니프티\nNokia\t노키아\nOatly\t오틀리\nObama\t오바마\nOrban\t오르반\nOrbán\t오르반\nOsaka\t오사카\nOscar\t오스카\nPAC-2\t팩투\nPAC-3\t팩쓰리\nPM2.5\t피엠이쩜오\nPapua\t파푸아\nParis\t파리\nPatel\t파텔\nPepsi\t펩시\nPiaui\t피아우이\nPiauí\t피아우이\nPosco\t포스코\nPrada\t프라다\nPupuk\t푸푹\nPutin\t푸틴\nQAFCO\t카프코\nQatar\t카타르\nQuito\t키토\nRADAR\t레이더\nRE100\t알이백\nREDD+\t레드플러스\nRadar\t레이더\nReims\t랭스\nRoche\t로슈\nRolex\t롤렉스\nRubin\t루빈\nRubio\t루비오\nRutte\t뤼터\nS-400\t에스사백\nSAARC\t사크\nSABIC\t사빅\nSIPRI\t시프리\nSONAR\t소나\nSTART\t스타트\nSTOXX\t스톡스\nSachs\t삭스\nSatya\t사티아\nSaudi\t사우디\nSeoul\t서울\nShein\t쉬인\nShell\t셸\nSlack\t슬랙\nSoros\t소로스\nSpain\t스페인\nSteel\t스틸\nSteve\t스티브\nStoxx\t스톡스\nSudan\t수단\nSuper\t슈퍼\nSurin\t수린\nTIGER\t타이거\nTIMAC\t티막\nTOEFL\t토플\nTOEIC\t토익\nTOPIX\t토픽스\nTPHCM\t호찌민\nTWICE\t트와이스\nTakii\t다키이\nTerra\t테라\nTesla\t테슬라\nTexas\t텍사스\nThiel\t틸\nTibet\t티베트\nTinto\t틴토\nTokio\t도쿄\nTokyo\t도쿄\nTopix\t토픽스\nTrump\t트럼프\nTyson\t타이슨\nUAN28\t유에이엔 이십팔\nUAN30\t유에이엔 삼십\nUAN32\t유에이엔 삼십이\nUNIDO\t유니도\nUPCoM\t업콤\nUSB-C\t유에스비씨\nUpbit\t업비트\nVNeID\t브이엔이아이디\nVance\t밴스\nVolvo\t볼보\nWASDE\t와스디\nWagyu\t와규\nWarsh\t워시\nWaymo\t웨이모\nWells\t웰스\nWuhan\t우한\nXPeng\t샤오펑\nXi'an\t시안\nXpeng\t샤오펑\nYIMBY\t임비\nYahoo\t야후\nZeekr\t지커\naespa\t에스파\neVTOL\t이브이톨\nhumic\t휴믹\nhynix\t하이닉스\ni-SMR\t아이에스엠알\nmacOS\t맥오에스\nพัทยา\t파타야\nA100\t에이백\nA220\t에이이이공\nA320\t에이삼이공\nA321\t에이삼이일\nA330\t에이삼삼공\nA350\t에이삼오공\nA380\t에이삼팔공\nADIZ\t아디즈\nAESA\t에이사\nAGCO\t아그코\nAGRA\t아그라\nAGRI\t아그리\nAGRO\t아그로\nAIoT\t에이아이오티\nAMEX\t아멕스\nASEM\t아셈\nASIC\t에이식\nAceh\t아체\nAgro\t아그로\nAmEx\t아멕스\nAmex\t아멕스\nArla\t알라\nAsia\t아시아\nB-1B\t비원비\nB-52\t비오십이\nB200\t비이백\nB300\t비삼백\nBASF\t바스프\nBali\t발리\nBank\t뱅크\nBenz\t벤츠\nBild\t빌트\nBill\t빌\nBose\t보스\nBrin\t브린\nCBAM\t씨밤\nCBOT\t시봇\nCOAT\t코트",
        "CUDA\t쿠다\nCali\t칼리\nCiti\t씨티\nCook\t쿡\nCorp\t코프\nD.C.\t디씨\nDART\t다트\nDDR4\t디디알포\nDDR5\t디디알파이브\nDINK\t딩크\nDOGE\t도지\nDeFi\t디파이\nDefi\t디파이\nDell\t델\nDoge\t도지\nEBay\t이베이\nEFTA\t에프타\nENSO\t엔소\nElon\t일론\nEmmy\t에미\nEric\t에릭\nF-16\t에프십육\nF-22\t에프이십이\nF-35\t에프삼십오\nFANG\t팡\nFEMA\t피마\nFIBA\t피바\nFIRE\t파이어\nFLUX\t플럭스\nFTSE\t풋시\nFace\t페이스\nFink\t핑크\nFord\t포드\nFund\t펀드\nGMAT\t지맷\nGOAT\t고트\nGaza\t가자\nGenZ\t젠지\nGrab\t그랩\nGrok\t그록\nH100\t에이치백\nH1N1\t에이치일엔일\nH200\t에이치이백\nH3N2\t에이치삼엔이\nH5N1\t에이치오엔일\nH5N6\t에이치오엔육\nH5N8\t에이치오엔팔\nH7N9\t에이치칠엔구\nH9N2\t에이치구엔이\nHBM3\t에이치비엠쓰리\nHBM4\t에이치비엠포\nHCMC\t호찌민\nHang\t항\nHome\t홈\nHuma\t휴마\nICAO\t이카오\nISIS\t아이시스\nITER\t이터\nIger\t아이거\nIkea\t이케아\nIonQ\t아이온큐\nIran\t이란\nJAXA\t작사\nJDAM\t제이댐\nJGAP\t제이갭\nJack\t잭\nJeff\t제프\nJobs\t잡스\nKASA\t카사\nKG그룹\t케이지그룹\nKG스틸\t케이지스틸\nKIKO\t키코\nKOSA\t코사\nKOVO\t코보\nKiev\t키이우\nKimi\t키미\nKobe\t고베\nKoch\t코크\nKyiv\t키이우\nLIFE\t라이프\nLUNA\t루나\nLaos\t라오스\nLego\t레고\nLima\t리마\nLula\t룰라\nLuna\t루나\nLyft\t리프트\nLyon\t리옹\nMAGA\t마가\nMOOC\t무크\nMQ-9\t엠큐나인\nMark\t마크\nMerz\t메르츠\nMeta\t메타\nMets\t메츠\nModi\t모디\nMpox\t엠폭스\nMuse\t뮤즈\nMusk\t머스크\nNAMA\t나마\nNEIS\t나이스\nNICE\t나이스\nNOAA\t노아\nNike\t나이키\nNoem\t놈\nNovo\t노보\nOlam\t올람\nOpus\t오퍼스\nP2O5\t인산\nPISA\t피사\nPM10\t피엠십\nPadi\t파디\nPará\t파라\nQwen\t큐원\nRAND\t랜드\nRISE\t라이즈\nRQ-4\t알큐포\nRabi\t라비\nRiau\t리아우\nSAGA\t사가\nSBTi\t에스비티아이\nSM-3\t에스엠쓰리\nSM-6\t에스엠식스\nSOFA\t소파\nSOFR\t소파\nSPAM\t스팸\nSTEM\t스템\nSaaS\t사스\nSeng\t셍\nSiri\t시리\nSony\t소니\nSora\t소라\nSpam\t스팸\nT-50\t티오십\nTASS\t타스\nTEPS\t텝스\nTIME\t타임\nTemu\t테무\nToss\t토스\nTron\t트론\nUNEP\t유넵\nUSDA\t유에스디에이\nUSIM\t유심\nUber\t우버\nUeda\t우에다\nVale\t발레\nVera\t베라\nVisa\t비자\nWADA\t와다\nWeb3\t웹쓰리",
        "Wuxi\t우시\nXBOX\t엑스박스\nXbox\t엑스박스\nYARA\t야라\nYale\t예일\nYara\t야라\nYelp\t옐프\nZara\t자라\nZika\t지카\nZoom\t줌\na16z\t에이식스틴지\naT센터\t에이티센터\ndLLM\t디엘엘엠\neBay\t이베이\neSIM\t이심\niMac\t아이맥\niPad\t아이패드\nmRNA\t엠알엔에이\nmpox\t엠폭스\nsLLM\t에스엘엘엠\ntael\t냥\nA.X\t에이닷엑스\nACE\t에이스\nArm\t암\nB-2\t비투\nB2B\t비투비\nB2C\t비투씨\nB2G\t비투지\nBYD\t비야디\nC2C\t씨투씨\nCH4\t씨에이치포\nCO2\t씨오투\nCO₂\t씨오투\nD.C\t디씨\nD2C\t디투씨\nDAX\t닥스\nDow\t다우\nE10\t이텐\nE15\t이피프틴\nE20\t이트웬티\nE27\t이트웬티세븐\nE30\t이서티\nE85\t이에이티파이브\nEXO\t엑소\nFED\t연준\nFed\t연준\nG2G\t지투지\nH20\t에이치이십\nHuế\t후에\nICE\t아이스\nIVE\t아이브\nInc\t인크\nIoT\t아이오티\nJio\t지오\nK+S\t케이플러스에스\nK2O\t케이투오\nKCl\t케이씨엘\nKia\t기아\nLIV\t리브\nLtd\t리미티드\nN2O\t아산화질소\nNH3\t암모니아\nNIO\t니오\nNO2\t이산화질소\nNOx\t녹스\nNio\t니오\nO2O\t오투오\nOur\t아워\nP2P\t피투피\nPIM\t핌\nPS5\t피에스파이브\nPS6\t피에스식스\nPSY\t싸이\nPhD\t피에이치디\nPwC\t피더블유씨\nSKY\t스카이\nSO2\t이산화황\nSOx\t속스\nSam\t샘\nSoC\t에스오씨\nTim\t팀\nVIX\t빅스\nVeo\t비오\nWSJ\t월스트리트저널\nWiz\t위즈\niOS\t아이오에스\niPS\t아이피에스\nsLM\t에스엘엠\nxAI\t엑스에이아이\nE5\t이파이브\nF1\t에프원\nK2\t케이투\nK9\t케이나인\nTV\t티브이\nXi\t시진핑\naT\t에이티\npH\t피에이치\ntv\t티브이",
    };
    /** 단위: 쓴 글, 숫자 뒤에서 읽는 말, 숫자 없이도 바꿀지("1"), 숫자 앞에 붙는 말(시속·리터당) */
    private static final String[] DICT_UNITS_SRC = {
        "bushels\t부셸\t0\t\nEFLOPS\t엑사플롭스\t0\t\nPFLOPS\t페타플롭스\t0\t\nTFLOPS\t테라플롭스\t0\t\nbushel\t부셸\t0\t\nkg/10a\t킬로그램\t0\t십 아르당\nkm/kWh\t킬로미터\t0\t킬로와트시당\ntCO2eq\t이산화탄소환산톤\t0\t\nBq/kg\t베크렐\t0\t킬로그램당\nCO2eq\t이산화탄소 환산\t0\t\nFLOPS\t플롭스\t1\t\nMMBTU\t백만 비티유\t0\t\nMMBtu\t백만 비티유\t1\t\nWh/kg\t와트시\t0\t킬로그램당\nacres\t에이커\t0\t\nbbl/d\t배럴\t0\t하루\nbu/ac\t부셸\t0\t에이커당\nkg/ha\t킬로그램\t0\t헥타르당\nkgf·m\t킬로그램포스미터\t0\t\nknots\t노트\t0\t\nmS/cm\t밀리지멘스퍼센티미터\t0\t\nmSv/h\t밀리시버트\t0\t시간당\nmg/dL\t밀리그램\t0\t데시리터당\nmg/kg\t밀리그램\t0\t킬로그램당\nmm/hr\t밀리미터\t0\t시간당\nmmBtu\t백만 비티유\t0\t\ntCO2e\t이산화탄소환산톤\t0\t\n°Brix\t브릭스\t0\t\nµSv/h\t마이크로시버트\t0\t시간당\nµg/m³\t마이크로그램\t0\t세제곱미터당\nμSv/h\t마이크로시버트\t0\t시간당\nμg/m3\t마이크로그램\t0\t세제곱미터당\nμg/m³\t마이크로그램\t0\t세제곱미터당\nBq/L\t베크렐\t0\t리터당\nBrix\t브릭스\t0\t\nGB/s\t기가바이트\t0\t초당\nGbps\t기가비피에스\t0\t\nKbps\t킬로비피에스\t0\t\nKcal\t킬로칼로리\t0\t\nMB/s\t메가바이트\t0\t초당\nMbps\t메가비피에스\t0\t\nMtoe\t백만 티오이\t0\t\nTB/s\t테라바이트\t0\t초당\nTbps\t테라비피에스\t0\t\nWh/L\t와트시\t0\t리터당\nacre\t에이커\t0\t\nbrix\t브릭스\t0\t\nbu/a\t부셸\t0\t에이커당\ndS/m\t데시지멘스퍼미터\t0\t\ng/km\t그램\t0\t킬로미터당\ninch\t인치\t0\t\nkbps\t킬로비피에스\t0\t\nkcal\t킬로칼로리\t1\t\nkg/a\t킬로그램\t0\t아르당\nkg·m\t킬로그램미터\t0\t\nkm/L\t킬로미터\t0\t리터당\nkm/s\t킬로미터\t0\t초속\nm3/s\t세제곱미터\t0\t초당\nmbar\t밀리바\t0\t\nmg/L\t밀리그램\t0\t리터당\nmg/l\t밀리그램\t0\t리터당\nmm/h\t밀리미터\t0\t시간당\nmmHg\t수은주밀리미터\t0\t\nm³/s\t세제곱미터\t0\t초당\nnits\t니트\t0\t\nsqft\t제곱피트\t0\t\nt/ha\t톤\t0\t헥타르당\ntons\t톤\t0\t\n㎍/m³\t마이크로그램\t0\t세제곱미터당\nBtu\t비티유\t1\t\nGHz\t기가헤르츠\t0\t\nGPa\t기가파스칼\t0\t\nGWp\t기가와트피크\t0\t\nKWh\t킬로와트시\t0\t\nKwh\t킬로와트시\t0\t\nMBq\t메가베크렐\t0\t\nMHz\t메가헤르츠\t0\t\nMPa\t메가파스칼\t0\t\nMVA\t메가볼트암페어\t0\t\nMWp\t메가와트피크\t0\t\nN·m\t뉴턴미터\t0\t\nTHz\t테라헤르츠\t0\t\nTon\t톤\t0\t\natm\t기압\t0\t\nb/d\t배럴\t0\t하루\nbar\t바\t0\t\nbbl\t배럴\t1\t\nbpd\t배럴\t0\t하루\nbps\t베이시스포인트\t0\t\ncal\t칼로리\t0\t\ncm2\t제곱센티미터\t0\t\ncm²\t제곱센티미터\t0\t\ncm³\t세제곱센티미터\t0\t\ndBA\t데시벨\t0\t\ndpi\t디피아이\t0\t\nfps\t에프피에스\t0\t\nft²\t제곱피트\t0\t\ng/L\t그램\t0\t리터당\ngal\t갤런\t0\t\nhPa\t헥토파스칼\t0\t\nhrs\t시간\t0\t\nkBq\t킬로베크렐\t0\t\nkHz\t킬로헤르츠\t0\t\nkPa\t킬로파스칼\t0\t\nkVA\t킬로볼트암페어\t0\t\nkWh\t킬로와트시\t1\t\nkWp\t킬로와트피크\t0\t\nkgf\t킬로그램포스\t0\t\nkwh\t킬로와트시\t0\t\nlbs\t파운드\t0\t\nmAh\t밀리암페어시\t0\t\nmSv\t밀리시버트\t0\t\nmcg\t마이크로그램\t0\t\nmin\t분\t0\t\nmm2\t제곱밀리미터\t0\t\nmm²\t제곱밀리미터\t0\t\nmph\t마일\t0\t시속\nnit\t니트\t0\t\nnmi\t해리\t0\t\nozt\t트로이온스\t0\t\nppb\t피피비\t0\t\nppi\t피피아이\t0\t\nppm\t피피엠\t1\t\nppt\t피피티\t0\t\npsi\t피에스아이\t0\t\nrpm\t알피엠\t0\t\nsec\t초\t0\t\ntoe\t티오이\t0\t\nton\t톤\t0\t\n°Bx\t브릭스\t0\t\nµSv\t마이크로시버트\t0\t\nμSv\t마이크로시버트\t0\t\n㎍/㎥\t마이크로그램\t0\t세제곱미터당\n㎥/s\t세제곱미터\t0\t초당\n%P\t퍼센트포인트\t0\t\nAh\t암페어시\t0\t\nBP\t베이시스포인트\t0\t\nBq\t베크렐\t0\t\nEB\t엑사바이트\t0\t\nGJ\t기가줄\t0\t\nGb\t기가비트\t0\t\nGt\t기가톤\t0\t\nGy\t그레이\t0\t\nHP\t마력\t0\t\nHz\t헤르츠\t0\t\nKG\t킬로그램\t0\t\nKM\t킬로미터\t0\t\nKW\t킬로와트\t0\t\nKg\t킬로그램\t1\t\nKm\t킬로미터\t0\t",
        "Kw\t킬로와트\t0\t\nMJ\t메가줄\t0\t\nMM\t밀리미터\t0\t\nMT\t톤\t0\t\nMb\t메가비트\t0\t\nMt\t메가톤\t0\t\nNm\t뉴턴미터\t0\t\nPB\t페타바이트\t0\t\nPa\t파스칼\t0\t\nSv\t시버트\t0\t\nTW\t테라와트\t0\t\nTb\t테라비트\t0\t\nWh\t와트시\t0\t\nZB\t제타바이트\t0\t\nac\t에이커\t0\t\nbu\t부셸\t0\t\ncc\t시시\t0\t\ncm\t센티미터\t1\t\ndB\t데시벨\t0\t\ndL\t데시리터\t0\t\nft\t피트\t0\t\nha\t헥타르\t1\t\nhp\t마력\t0\t\nhr\t시간\t0\t\nkA\t킬로암페어\t0\t\nkB\t킬로바이트\t0\t\nkJ\t킬로줄\t0\t\nkL\t킬로리터\t0\t\nkN\t킬로뉴턴\t0\t\nkV\t킬로볼트\t0\t\nkg\t킬로그램\t1\t\nkm\t킬로미터\t1\t\nkΩ\t킬로옴\t0\t\nlb\t파운드\t0\t\nm3\t세제곱미터\t0\t\nmA\t밀리암페어\t0\t\nmV\t밀리볼트\t0\t\nmW\t밀리와트\t0\t\nmi\t마일\t0\t\nmm\t밀리미터\t1\t\nms\t밀리초\t0\t\nm³\t세제곱미터\t0\t\nng\t나노그램\t0\t\nnm\t나노미터\t0\t\nns\t나노초\t0\t\noz\t온스\t1\t\ntf\t톤포스\t0\t\nyd\t야드\t0\t\n°F\t도\t0\t화씨\nµg\t마이크로그램\t0\t\nµm\t마이크로미터\t0\t\nµs\t마이크로초\t0\t\nμL\t마이크로리터\t0\t\nμm\t마이크로미터\t0\t\nμs\t마이크로초\t0\t\nV\t볼트\t0\t\nW\t와트\t0\t\nl\t리터\t0\t\nÅ\t옹스트롬\t0\t\nΩ\t옴\t0\t\n℉\t도\t0\t화씨\n㎃\t밀리암페어\t0\t\n㎅\t킬로바이트\t0\t\n㎆\t메가바이트\t0\t\n㎇\t기가바이트\t0\t\n㎈\t칼로리\t0\t\n㎉\t킬로칼로리\t0\t\n㎎\t밀리그램\t0\t\n㎐\t헤르츠\t0\t\n㎑\t킬로헤르츠\t0\t\n㎒\t메가헤르츠\t0\t\n㎓\t기가헤르츠\t0\t\n㎖\t밀리리터\t0\t\n㎗\t데시리터\t0\t\n㎘\t킬로리터\t0\t\n㎚\t나노미터\t0\t\n㎛\t마이크로미터\t0\t\n㎟\t제곱밀리미터\t0\t\n㎠\t제곱센티미터\t0\t\n㎤\t세제곱센티미터\t0\t\n㎥\t세제곱미터\t0\t\n㎧\t미터\t0\t초속\n㎩\t파스칼\t0\t\n㎪\t킬로파스칼\t0\t\n㎫\t메가파스칼\t0\t\n㎱\t나노초\t0\t\n㎲\t마이크로초\t0\t\n㎳\t밀리초\t0\t\n㎸\t킬로볼트\t0\t\n㎽\t밀리와트\t0\t\n㏃\t베크렐\t0\t\n㏄\t시시\t0\t\n㏈\t데시벨\t0\t\n㏋\t마력\t0\t\n㏙\t피피엠\t0\t\n㏜\t시버트\t0\t",
    };
    private static final String[][] DICT_WORDS = rows(DICT_WORDS_SRC, 2), DICT_UNITS = rows(DICT_UNITS_SRC, 4);
    /** 숫자·기호 바꿈 (data/pron-rules.json) */
    private static final String[][] RULES = {
        {"㈜|\\(주\\)|㈔|\\(사\\)(?=[가-힣])", ""},
        {"[①-⑳➀-➓❶-❿]\\s?", " "},
        {"‥", "…"},
        {"\\.{2,}(?=[\\d'\"‘“])", "… "},
        {"＜", "<"},
        {"＞", ">"},
        {"(?<![\\d,.])(\\d{1,2}),(\\d{2}),(\\d{2}),(\\d{3})(?![\\d,])", "$1$2$3$4"},
        {"(?<![\\d,.])(\\d{1,2}),(\\d{2}),(\\d{3})(?![\\d,])", "$1$2$3"},
        {"((?:19|20)\\d{2})\\s?[./-]\\s?0?(\\d{1,2})\\s?[./-]\\s?0?(\\d{1,2})(?!\\d)\\.?", "$1년 $2월 $3일"},
        {"((?:19|20)\\d{2})\\.0([1-9])(?![\\d.]|\\s?[%가-힣A-Za-z])", "$1년 $2월"},
        {"(?<![\\d.,:])0([1-9])(?=(?:월|일|시|분)(?![가-힣]{2}))", "$1"},
        {"(\\d)\\s?¢", "$1 센트"},
        {"(\\d)\\s?(%p|%포인트|%|℃|㎏|kg|ha|km|톤|만|억|조)\\s?[-–]\\s?(?=\\d)", "$1$2에서 "},
        {"(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?~\\s?(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?에서\\s?(\\d[\\d,.]*\\s?[만억조천]?\\s?(?:원|달러|톤|명|%)?)\\s?~\\s?(?=\\d)", "$1 내지 $2에서 $3 내지 "},
        {"(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?(?:년|연)(?![가-힣]{2})", "연 $1"},
        {"(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?일(?![가-힣]{2})", "하루 $1"},
        {"(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터|명|대|건|개))\\s?/\\s?월(?![가-힣]{2})", "월 $1"},
        {"(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터))\\s?/\\s?(시간|마리|포대|포|병|개|평|건|대)(?![가-힣]{2})", "$2당 $1"},
        {"(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:[조억만천]+\\s?)?(?:%|원|달러|유로|위안|엔|루피|루피아|동|톤|t|kg|㎏|L|리터))\\s?/\\s?10\\s?a(?![A-Za-z가-힣]{2})", "10아르당 $1"},
        {"(?<![A-Za-z])((?:IS|ISO|IEC|KS|EN|BS|ASTM)(?:[ /-]?[A-Z]{1,3})?[ -]?\\d[\\d-]*):(?=(?:19|20)\\d{2})", "$1, "},
        {"(?<![A-Za-z0-9])([A-Z])-([1-9])-([1-9])(?![\\d-])", "{abc1}{en2} {en3}"},
        {"(?<![A-Za-z0-9.])([A-Z]{1,3})([24])([A-Z]{1,3})(?![A-Za-z0-9])", "{abc1}{en2}{abc3}"},
        {"(?<![\\d+])1\\+\\+(?![\\d+])", "투플러스"},
        {"(?<![\\d+])1\\+(?=\\s?(?:등급|한우|급))", "원플러스"},
        {"(?<![\\d+])1\\s?\\+\\s?1(?!\\d|\\s?=)", "원 플러스 원"},
        {"(?<![\\d+])2\\s?\\+\\s?1(?=\\s?(?:행사|증정|상품|할인|이벤트))", "투 플러스 원"},
        {"(\\d)\\s?\\+\\s?(?=[\\dNnα])", "$1 플러스 "},
        {"α", "알파"},
        {"(?<![A-Za-z])FY\\s?((?:19|20)\\d{2})[-–/](\\d{2})(?!\\d)", "$1 $2 회계연도"},
        {"(?<![A-Za-z])FY\\s?'?(\\d{2}|(?:19|20)\\d{2})(?!\\d)(?:년(?!도)|년도)?", "$1 회계연도"},
        {"((?:19|20)\\d{2})[-–/](\\d{2})(?=\\s?(?:시즌|회계연도|학년도|년도|마케팅연도|양곡연도))", "$1 $2"},
        {"((?:19|20)\\d{2})\\s?[~-]\\s?((?:19|20)\\d{2})(학년도|년도|시즌|회계연도)", "{sino1}에서 {sino2} $3"},
        {"(?<![\\d.,])(\\d)\\s?[xX×]\\s?(\\d)(?=\\s?(?:근무|휴무|농구))", "$1 대 $2"},
        {"(?<![A-Za-z\\d.,])(\\d{1,5})\\s?[xX]\\s?(?=\\d)", "$1 곱하기 "},
        {"(그록|제미나이|소넷|오퍼스|하이쿠|페이블|큐원|딥시크|윈도|플레이스테이션|아이폰|스위치|타입|레벨|시즌|파트|챕터|Grok|Gemini|Sonnet|Opus|Haiku|Fable|Qwen|Windows|PlayStation|iPhone|Level|Season|Part)\\s([1-9])(?![\\d.,~-]\\d|\\d|\\s?(?:개|명|대|월|년|일|위|번|차|%|배|곳|세|시|종|회|분|만|억|천|단계|주))", "$1 {en2}"},
        {"(?<![\\d.,월~-])(?<!월 )(?=1\\s?[~-]\\s?2|2\\s?[~-]\\s?3|3\\s?[~-]\\s?4|4\\s?[~-]\\s?5|5\\s?[~-]\\s?6|6\\s?[~-]\\s?7|7\\s?[~-]\\s?8|8\\s?[~-]\\s?9)([1-9])\\s?[~-]\\s?([2-9])\\s?(년(?!대|생|형|산|도|월)|주(?!년|차|일|자|택|식|요)|개월|분(?!기|의|야)|초(?!등|기)|회(?!차|의|사)|일(?=\\s?(?:간|동안|정도|만에|안에|내|뒤|후|쯤|가량|마다|이내)))", "{sino1}{sino2} $3"},
        {"((?:원전|원자로|발전기|터빈|미사일|드론|무인기|헬기|전투기|항공기|비행기|위성|로켓|발사대|보일러|고로|승강기|엘리베이터|크레인|충전기|저장탱크|탱크|고분|무덤|SMR)[가-힣]{0,2}[ ,]{1,2}(?:[가-힣]{1,4} ){0,2})(?<!제)([1-9]\\d?)기(?![가-힣]*생|압|술|관|준|존|업|록)", "$1{nat2} 기"},
        {"(?<![\\d.,제])([1-9]\\d?)기(?=(?:의|를)?\\s?(?:원전|원자로|미사일|탄도미사일|드론|무인기|위성|풍력|가스터빈|발전기|발사대)(?![가-힣]*(?:사업|계획)))", "{nat1} 기"},
        {"((?:전투기|드론|버스|차량|트랙터|헬기|전차|장갑차|자주포|트럭|택시|승용차|항공기|여객기|콤바인|이앙기|로봇|서버|충전기|카메라|KF-21|F-\\d{2}[A-Z]?|K[29][A-Z]?)[가-힣]{0,2} )(\\d{0,2}0)대(?![가-힣]*(?:남|여|운전|청|직))", "$1$2 대"},
        {"(?<![\\d.,])(\\d{1,3})번(?=\\s?(?:주간|주간고속|고속|연방)\\s?(?:고속)?(?:도로|하이웨이))", "{sino1} 번"},
        {"(\\d)점(?=[^가-힣]|[을를이가은는도만에의과]|차)", "$1 점"},
    };
    // </사전>
    /** 사전 글 덩이('쓴 글\t소리' 줄들)를 표로 */
    private static String[][] rows(String[] src, int n) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String chunk : src) for (String line : chunk.split("\n")) out.add(java.util.Arrays.copyOf(line.split("\t", -1), n));
        return out.toArray(new String[0][]);
    }

    /** LATIN + 사전 낱말 + 숫자 없이도 바꾸는 단위, 긴 것부터 */
    private static final String[][] LATIN_ALL;
    static {
        java.util.LinkedHashMap<String, String> all = new java.util.LinkedHashMap<>();
        for (String[] x : LATIN) all.putIfAbsent(x[0], x[1]);
        for (String[] x : DICT_WORDS) all.putIfAbsent(x[0], x[1]);
        for (String[] x : DICT_UNITS) if ("1".equals(x[2])) all.putIfAbsent(x[0], x[1]);
        java.util.List<String[]> list = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, String> e : all.entrySet()) list.add(new String[] {e.getKey(), e.getValue()});
        list.sort((a, b) -> b[0].length() - a[0].length()); // 같은 길이는 넣은 순서 그대로 (js의 sort도 안정 정렬)
        LATIN_ALL = list.toArray(new String[0][]);
    }
    private static final Pattern[] LATIN_RES = new Pattern[LATIN_ALL.length];
    static {
        for (int i = 0; i < LATIN_ALL.length; i++) LATIN_RES[i] = Pattern.compile("(?<![A-Za-z0-9À-ɏ])" + Pattern.quote(LATIN_ALL[i][0]) + "(?![A-Za-z0-9À-ɏ]|[.-]\\d)" + Pron.JOSA); // JOSA는 아래에 있어 이름을 앞에 붙인다(앞 참조 오류)
    }
    private static final Pattern DOTTED = Pattern.compile("(?<![A-Za-z0-9])((?:[A-Z]\\.){2,}[A-Z]?)(?![A-Za-z])");
    /** 한글 바로 뒤 괄호 속 영문(엡스타인(Epstein), 이산화탄소(CO2))은 한 번 더 읽지 않는다 */
    private static final Pattern LATIN_PAREN = Pattern.compile("([가-힣])\\s?\\(([A-Za-z][A-Za-z0-9 .,'&+-]*)\\)");
    private static final Pattern AMP = Pattern.compile("(?<![A-Za-z0-9])([A-Z]{1,3})\\s?&\\s?([A-Z]{1,3})(?![A-Za-z])");
    private static final Pattern CAPS = Pattern.compile("(?<![A-Za-z0-9À-ɏ])[A-Z]{2,5}(?![A-Za-z0-9À-ɏ])(?!-\\d)");
    private static final Pattern CAP_HANGUL = Pattern.compile("(?<![A-Za-z0-9À-ɏ])[A-Z](?=-?[가-힣]|[^A-Za-z0-9À-ɏ]|$)"); // 홀로 선 X·J도 낱자로

    private static final Pattern FLU = Pattern.compile("(?<![A-Za-z0-9])H(\\d{1,2})(?=형)");
    // 대문자로만 쓴 이름도 사전대로 (PETRONAS → Petronas 페트로나스). 여섯 글자 이상만 (js/pron.js의 DICT_LOWER·CAPS_WORD, 2026-11-26)
    private static final java.util.Map<String, String> DICT_LOWER = new java.util.HashMap<>();
    static {
        for (String[] x : LATIN_ALL) DICT_LOWER.putIfAbsent(x[0].toLowerCase(java.util.Locale.ROOT), x[1]);
    }
    private static final Pattern CAPS_WORD = Pattern.compile("(?<![A-Za-z0-9À-ɏ])([A-Z]{6,})(?![A-Za-z0-9À-ɏ])" + Pron.JOSA); // JOSA는 아래에 있어 이름을 앞에 붙인다
    // 나라 이름에 붙은 영문 약어는 띄어 읽는다: 미국FCC → 미국 FCC. LG전자·MZ세대·KTX역은 붙인 채로 (js/pron.js의 COUNTRY_CAPS)
    private static final Pattern COUNTRY_CAPS = Pattern.compile("(미국|한국|중국|일본|영국|독일|프랑스|인도|베트남|러시아|대만|호주|캐나다|유럽|북한|태국|브라질|인도네시아|필리핀|말레이시아)([A-Z]{2,})(?![A-Za-z0-9])");
    private static final Pattern MIG = Pattern.compile("(?<![A-Za-z])MiG-?(\\d{1,3})(?!\\d)");
    private static final Pattern SU = Pattern.compile("(?<![A-Za-z])Su-(\\d{2})(?!\\d)");

    private static final Pattern NUM_LETTER = Pattern.compile("(?<![A-Za-z\\d.,])(\\d{1,4})([a-z])(?![A-Za-z\\d])");
    private static final Pattern NUM_LATIN = Pattern.compile("(?<![\\d.,])\\d+(?=[A-Za-z])");
    private static final Pattern LATIN_NUM = Pattern.compile("([A-Za-z])-?(\\d+)");

    private static String spell(String w) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length(); i++) b.append(ABC[w.charAt(i) - 'A']);
        return b.toString();
    }

    static String latin(String s) {
        s = COUNTRY_CAPS.matcher(s).replaceAll("$1 $2");
        s = each(s, MIG, x -> "미그" + sino(x.group(1))); // 전투기
        s = each(s, SU, x -> "수호이" + sino(x.group(1)));
        for (int i = 0; i < LATIN_ALL.length; i++) {
            Matcher lm = LATIN_RES[i].matcher(s);
            if (!lm.find()) continue;
            String sound = LATIN_ALL[i][1];
            StringBuffer lb = new StringBuffer();
            do lm.appendReplacement(lb, Matcher.quoteReplacement(josa(sound, lm.group(1)))); while (lm.find());
            lm.appendTail(lb);
            s = lb.toString();
        }
        s = each(s, CAPS_WORD, x -> {
            String hit = DICT_LOWER.get(x.group(1).toLowerCase(java.util.Locale.ROOT));
            return hit == null ? x.group() : josa(hit, x.group(2));
        });
        // 조류인플루엔자 H5형은 사전의 H5N1(에이치오엔일)처럼 우리말 숫자로 (js/pron.js와 같게, 2026-11-23)
        s = each(s, FLU, x -> "에이치" + sino(x.group(1)));
        // 사전에 없는 영문+숫자 모델명: 낱자 + 한 자리는 영어 숫자, 두 자리 이상은 한자어 (S25 에스이십오, EV9 이브이나인, U-20 유이십)
        s = each(s, MODEL, x -> josa(modelSound(x.group(1), x.group(2)), x.group(3)));
        // 그래도 영문에 붙어 남은 숫자: 픽셀 9a 구에이, 9X 구 엑스 (js/pron.js와 같게, 2026-12-31)
        s = each(s, NUM_LETTER, x -> sino(x.group(1)) + spell(x.group(2).toUpperCase(java.util.Locale.ROOT)));
        s = each(s, NUM_LATIN, x -> (x.group().length() > 4 ? digits1(x.group()) : sino(x.group())) + " ");
        s = each(s, LATIN_NUM, x -> x.group(1) + " " + (x.group(2).length() > 3 ? digits1(x.group(2)) : sino(x.group(2))));
        Matcher dm = DOTTED.matcher(s); // B.C., A.W. → 비씨, 에이더블유
        StringBuffer db = new StringBuffer();
        while (dm.find()) dm.appendReplacement(db, Matcher.quoteReplacement(spell(dm.group(1).replace(".", ""))));
        dm.appendTail(db);
        s = db.toString();
        Matcher m = AMP.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(spell(m.group(1)) + "앤" + spell(m.group(2))));
        m.appendTail(sb);
        m = CAPS.matcher(sb.toString());
        sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(spell(m.group()))); // 사전에 없는 대문자 약어는 낱자로 (USDA, 2026-10-26)
        m.appendTail(sb);
        s = sb.toString();
        return spellAll(CAP_HANGUL, s);
    }

    private static String spellAll(Pattern p, String s) {
        Matcher m = p.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(spell(m.group())));
        m.appendTail(sb);
        return sb.toString();
    }

    static String say(String text) {
        if (text == null || text.isEmpty()) return text;
        String s = symbols(latin(numbers(LATIN_PAREN.matcher(text).replaceAll("$1"))));
        for (int i = 0; i < WORDS.length; i++) s = WORD_RES[i].matcher(s).replaceAll("$1" + Matcher.quoteReplacement(WORDS[i][1]));
        s = adnominal(s.replace("\u2060", ""));
        s = stations(s);
        return pauses(s);
    }

    private static String adnominal(String s) {
        Matcher m = ADNOMINAL.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String a = m.group(1);
            String r = jong(a.charAt(0)) == 8 ? a + " " + tense(m.group(2)) : m.group();
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String stations(String s) {
        Matcher m = STATION.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String name = m.group(1);
            int j = jong(name.charAt(name.length() - 1));
            String r = NOT_STATION.matcher(name).find() || j == 0 ? m.group() : name + (j == 8 ? "력" : "녁");
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String pauses(String s) {
        Matcher m = SENTENCE.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String sent = m.group();
            int k = 0;
            while (k < sent.length() && Character.isWhitespace(sent.charAt(k))) k++;
            String t = sent.substring(k);
            Matcher lm = LEAD.matcher(t);
            if (lm.find()) {
                String next = t.substring(lm.end()).split("\\s", -1)[0];
                if (!(LEAD_SOFT.matcher(lm.group(1)).matches() && ADN.matcher(next).matches())) t = lm.group(1) + ", " + t.substring(lm.end());
            }
            t = ACCORDING.matcher(t).replaceAll("$1, ");
            if (t.length() >= 30) t = links(t);
            m.appendReplacement(sb, Matcher.quoteReplacement(sent.substring(0, k) + t));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String links(String t) {
        Matcher m = LINK.matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String before = t.substring(0, m.start());
            before = before.substring(before.lastIndexOf(',') + 1);
            String after = t.substring(m.end()).split("[,.?!]", -1)[0];
            // 이음 끝 바로 뒤가 같은 꾸밈 안이면 쉬지 않는다 (주인 '말이 엉뚱하게 떨어진다', 2026-10-27)
            String[] next = t.substring(m.end()).split("\\s+", -1);
            String end = m.group(1), n0 = next[0], n1 = next.length > 1 ? next[1] : "";
            boolean keep = end.equals("이고") && before.endsWith("적") && n0.matches("[가-힣]+(?:적인|한|운|은|른)") // 자율적이고 민주적인 조직
                    || (end.endsWith("며") || end.endsWith("면서")) && !end.matches(".*[라다]며") && n0.matches("[가-힣]{2,}(?:하는|되는)") // 결합하며 급변하는 시대
                    || end.matches(".*[라다]며") && n0.endsWith("게") && n1.matches("[가-힣]+(?:은|는|한|된|던|운)"); // 입법이라며 의기양양하게 내놓은
            String r = !keep && before.length() >= 12 && after.length() >= 10 ? m.group(1) + ", " : m.group();
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    // 숫자·기호 읽기: js/pron.js의 numbers·symbols와 같은 규칙
    private static final String[] DIG = {"영", "일", "이", "삼", "사", "오", "육", "칠", "팔", "구"};
    private static final Pattern EMERGENCY = Pattern.compile("(?<![\\d,.-])(11[2-49]|911)(?![\\d-]|[.,]\\d)");
    private static final Pattern EMERGENCY_WORD = Pattern.compile("\\s?(?:신고|구조|구급|소방|안전센터|상황실|종합상황|순찰|출동|대원)");
    private static final Pattern EMERGENCY_BARE = Pattern.compile("(?:에서|에|으로|로)?(?:[\\s,.)]|$)");
    private static final Pattern EMERGENCY_JOSA = Pattern.compile("(?:에서|에|으로|로)");
    private static final Pattern EMERGENCY_TOPIC = Pattern.compile("신고|구조|구급|소방|경찰|긴급|출동|화재|응급|전화");
    private static final Pattern GENERATION = Pattern.compile("(?<![\\d,.])([1-9])0([1-9])0(?=\\s?(?:세대(?!\\s?(?:규모|입주|단지|아파트|주택|분양))|청년|남녀|직장인|표심))");
    private static final String[] N1 = {"", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉"};
    private static final String[] N10 = {"", "열", "스물", "서른", "마흔", "쉰", "예순", "일흔", "여든", "아흔"};
    /** 모델명의 한 자리 숫자는 영어로 (EV9 이브이나인, 아이오닉 5 아이오닉 파이브). js/pron.js의 EN */
    private static final String[] EN = {"제로", "원", "투", "쓰리", "포", "파이브", "식스", "세븐", "에잇", "나인"};

    /** 전화번호는 한 자리씩, 0은 '공' (js/pron.js의 tel) */
    private static String tel(String d) {
        StringBuilder b = new StringBuilder();
        for (char c : d.toCharArray()) b.append(c == '0' ? "공" : DIG[c - '0']);
        return b.toString();
    }

    /** 찾은 곳마다 f의 결과로 바꾼다 (js의 replace(re, fn)) */
    private static String each(String s, Pattern p, java.util.function.Function<Matcher, String> f) {
        Matcher m = p.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(f.apply(m)));
        m.appendTail(sb);
        return sb.toString();
    }

    // 전화번호·대표번호·모델명 (js/pron.js numbers()와 같게, 2026-11-23)
    private static final Pattern PHONE = Pattern.compile("(?<![\\d-])(0\\d{1,2})-(\\d{3,4})-(\\d{4})(?![\\d-])");
    private static final Pattern PHONE_REP = Pattern.compile("(?<![\\d-])(1[5-9]\\d{2})-(\\d{4})(?![\\d-])(?!\\s?(?:년|시즌|학년))");
    private static final Pattern NO_AREA = Pattern.compile("(국번\\s?없이\\s?)(\\d{3,4})(?![\\d,.])");
    private static final Pattern SERVICE = Pattern.compile("(?<![\\d,.-])(1\\d{3})(?![\\d,.-])(?=(?:번|으로|로)?\\s?[가-힣]*(?:전화|콜센터|상담센터|헬프라인)(?![가-힣]))");
    // 해외 단위 (js/pron.js numbers()와 같게, 2026-11-26)
    private static final Pattern PENCE = Pattern.compile("(\\d+(?:\\.\\d+)?)p(?![A-Za-z0-9])");
    private static final Pattern PENCE_TOPIC = Pattern.compile("영국|파운드|£|펜스");

    private static final Pattern BOEING =Pattern.compile("(보잉|Boeing)\\s?(7\\d7)(?!\\d)");
    private static final Pattern EN_MODEL = Pattern.compile("(아이오닉|폴드|플립)\\s?([1-9])(?![\\d.,]\\d|\\d)");
    private static final java.util.Map<String, String> UNITS = new java.util.HashMap<>();
    /** 숫자 앞에 붙여 읽는 말: 리터당 오백 밀리그램, 화씨 백 도 (js/pron.js의 PRE) */
    private static final java.util.Map<String, String> PRE = new java.util.HashMap<>();
    static {
        String[][] u = {{"%p", "퍼센트포인트"}, {"%포인트", "퍼센트포인트"}, {"%", "퍼센트"}, {"퍼센트포인트", "퍼센트포인트"}, {"퍼센트", "퍼센트"},
            {"km/h", "킬로미터"}, {"kWh", "킬로와트시"}, {"MWh", "메가와트시"}, {"GWh", "기가와트시"}, {"TWh", "테라와트시"}, {"kW", "킬로와트"}, {"MW", "메가와트"}, {"GW", "기가와트"},
            {"km²", "제곱킬로미터"}, {"km2", "제곱킬로미터"}, {"㎢", "제곱킬로미터"}, {"km", "킬로미터"}, {"kg", "킬로그램"}, {"mg", "밀리그램"}, {"μg", "마이크로그램"}, {"㎍", "마이크로그램"},
            {"cm", "센티미터"}, {"mm", "밀리미터"}, {"ml", "밀리리터"}, {"mL", "밀리리터"}, {"㎡", "제곱미터"}, {"m²", "제곱미터"}, {"m2", "제곱미터"}, {"m", "미터"}, {"g", "그램"}, {"t", "톤"},
            {"ℓ", "리터"}, {"L", "리터"}, {"ha", "헥타르"}, {"ppm", "피피엠"}, {"bp", "베이시스포인트"}, {"GB", "기가바이트"}, {"TB", "테라바이트"}, {"MB", "메가바이트"}, {"℃", "도"}, {"°C", "도"}, {"°", "도"}};
        for (String[] x : u) UNITS.put(x[0], x[1]);
        UNITS.put("m/s", "미터");
        for (String[] x : DICT_UNITS) if (!UNITS.containsKey(x[0])) { UNITS.put(x[0], x[1]); if (!x[3].isEmpty()) PRE.put(x[0], x[3]); }
    }
    /** 숫자 뒤 단위: 긴 것부터 (km/h가 km보다 먼저) */
    private static final String UNIT;
    static {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>(java.util.Arrays.asList("%p", "%포인트", "%", "퍼센트포인트", "퍼센트", "km/h", "m/s", "kWh", "MWh", "GWh", "TWh", "kW", "MW", "GW",
            "km²", "km2", "㎢", "km", "kg", "mg", "μg", "㎍", "cm", "mm", "ml", "mL", "㎡", "m²", "m2", "m", "g", "t", "ℓ", "L", "ha", "ppm", "bp", "GB", "TB", "MB", "℃", "°C", "°"));
        for (String[] x : DICT_UNITS) set.add(x[0]);
        java.util.List<String> list = new java.util.ArrayList<>(set);
        list.sort((a, b) -> b.length() - a.length());
        StringBuilder b = new StringBuilder();
        for (String x : list) b.append(b.length() == 0 ? "" : "|").append(Pattern.quote(x));
        UNIT = b.toString();
    }
    // 안드로이드의 \\w·\\b는 한글도 낱말 글자로 쳐서 '제3차', '아이폰17'의 숫자를 놓쳤다: 영문·숫자를 직접 적는다 (2027-01-02)
    private static final Pattern NUM = Pattern.compile("(?<![A-Za-z0-9_.-])(?:(?<![^\\s(])(-))?(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.(\\d+))?(?:\\s*(" + UNIT + ")(?![A-Za-z])|(?!\\.?\\d)(?![A-Za-z]))");
    private static final String COUNTER = "번째|시간|군데|차례|켤레|송이|그루|마리|가지|사람|그릇|자루|봉지|포기|마디|끼(?!리)|개(?!월|국|사|년|소|항|교|층|조)|명|살|곳|달(?!러)|가구|바퀴|병(?!원|사|력|역|합|행|충|실|무|상|동|과|장|균)|권(?!리|한|역|고|자|위)|잔(?!액|고|여)|벌(?!금|써|어)|채(?!권)|척|통(?!화|신|계|합|과|령)|장(?!관|기"
        + "|애|면)|배(?!럴)|발(?=[을이의은로만도씩]?(?:[\\s,.]|$))|편(?=[을이의은만도씩과]?(?:[\\s,.]|$))|쌍(?!둥|방|용)|골(?=[을이의은로만도씩차]?(?:[\\s,.]|$))|칸(?!막|쿤)|컵(?!대|라|스)|농가|건(?!설|물|강|축|전|조|지|너|네|반|초|립|국|배|달|폐|평|어|담|의(?:안|서|문|했|하|사))|번(?!째"
        + "|지|호|길)(?!\\s?(?:출구|국도|지방도|도로|버스|타자|홀|게이트|트랙|채널|레인|환자|확진자|후보))";
    // 한자어로 읽은 숫자 뒤에 띄울 세는 말. 시·분도 띄운다: 십오 시 삼십 분 (js/pron.js와 같게, 2026-11-23). 삼분의 일·일분기는 그대로
    private static final Pattern SPACE_BEFORE = Pattern.compile("(?:" + COUNTER + "|원|건|톤|명|곳|회|팀|석(?!유|탄|방|사|굴)|두(?![가-힣]{2}|번|배)|종(?!목|료|류|합|사|자|교|전|일|가|결|편|속|로|점)|센트|마일|점|배(?!럴|당|추|달|송|급|터|구)|분(?![의기야석류리노양산할배자위단열쟁란해포업비사신명담출권교과수모진광점당화])|시(?!간|장|즌|청|민|군|의회|의원|도|정|각|점|대|공|설|리즈)|헥타르|킬로그램|킬로미터|미터|리터|에이커|배럴|그램)"); // 한글로 쓴 단위도 띄운다 (2026-11-27)
    private static final Pattern NATIVE = Pattern.compile("^\\s?(?:" + COUNTER + ")");
    private static final Pattern DAE = Pattern.compile("^\\s?대(?=[가를의는도만와씩로에]|\\s(?:이상|이하|가량|정도|씩|분)|[,.?!]|$)");
    private static final Pattern CLOCK = Pattern.compile("^\\s?시(?!간|장|즌|청|민|군|의회|의원|도|정|각|점|대|공|설|리즈)");
    private static final String[] ROUGH = {"", "한두", "두세", "서너", "네다섯", "대여섯", "예닐곱", "일고여덟"};
    private static final Pattern RANGE = Pattern.compile("(?<![\\d.,])(\\d{1,2})\\s*(?:~|-|에서\\s?)(\\d{1,2})(\\s?)(" + COUNTER + "|대(?=[가를의는도만와씩로\\s,.]|$))");
    private static final Pattern TIME = Pattern.compile("(?<![\\d:])([01]?\\d|2[0-4]):([0-5]\\d)(?![\\d:])");
    // 나라마다 통화 이름 (js/pron.js의 MONEY·CODES와 같게). ¥는 중국 얘기면 위안, 아니면 엔
    private static final String[][] MONEY_SIGNS = {
        {"US$", "달러"}, {"A$", "호주달러"}, {"AU$", "호주달러"}, {"C$", "캐나다달러"}, {"CA$", "캐나다달러"}, {"HK$", "홍콩달러"}, {"S$", "싱가포르달러"},
        {"NT$", "대만달러"}, {"NZ$", "뉴질랜드달러"}, {"R$", "헤알"}, {"Rp", "루피아"}, {"Rs.", "루피"}, {"Rs", "루피"}, {"RM", "링깃"},
        {"$", "달러"}, {"€", "유로"}, {"£", "파운드"}, {"₩", "원"}, {"₹", "루피"}, {"₫", "동"}, {"₽", "루블"}, {"฿", "바트"}, {"₱", "페소"}, {"₺", "리라"}, {"₦", "나이라"}, {"₴", "흐리브냐"},
    };
    private static final String[][] MONEY_CODES = {
        {"USD", "달러"}, {"EUR", "유로"}, {"JPY", "엔"}, {"CNY", "위안"}, {"RMB", "위안"}, {"GBP", "파운드"}, {"KRW", "원"}, {"VND", "동"}, {"INR", "루피"}, {"BRL", "헤알"}, {"RUB", "루블"},
        {"IDR", "루피아"}, {"THB", "바트"}, {"AUD", "호주달러"}, {"CAD", "캐나다달러"}, {"CHF", "스위스프랑"}, {"HKD", "홍콩달러"}, {"SGD", "싱가포르달러"}, {"TWD", "대만달러"},
        {"NZD", "뉴질랜드달러"}, {"MXN", "멕시코페소"}, {"MYR", "링깃"}, {"SAR", "리얄"}, {"AED", "디르함"}, {"ZAR", "랜드"}, {"NGN", "나이라"}, {"EGP", "이집트파운드"},
        {"PKR", "파키스탄루피"}, {"BDT", "타카"}, {"PLN", "즐로티"}, {"SEK", "크로나"}, {"NOK", "크로네"}, {"DKK", "크로네"}, {"ARS", "아르헨티나페소"}, {"CLP", "칠레페소"}, {"COP", "콜롬비아페소"},
    };
    private static final java.util.Map<String, String> MONEY_NAME = new java.util.HashMap<>();
    private static final String AMOUNT = "((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?)(\\s?[조억만천])?";
    private static final String JOSA = "(으로|로|을|를|은|는|과|와|이(?![가-힣])|가(?![가-힣]))?";
    /** 영문+숫자 모델명 (latin()이 쓴다). JOSA보다 뒤에 두어야 한다: 앞에 두면 자바가 '앞선 참조'로 거절한다 */
    private static final Pattern MODEL = Pattern.compile("(?<![A-Za-z0-9À-ɏ])([A-Z]{1,3})-?(\\d{1,4}(?:\\.\\d)?)(?![\\d.,]\\d|\\d|[A-Za-z])" + JOSA);

    /** 모델명 숫자: 한 자리는 영어(EV9), 두세 자리는 한자어로 붙여(S25), 소수(GPT-6.2)·네 자리(FY2026)는 띄어서 (js/pron.js의 modelSound, 2026-11-27) */
    private static String modelSound(String a, String b) {
        int dot = b.indexOf('.');
        if (dot >= 0) return spell(a) + " " + sino(b.substring(0, dot)) + "쩜" + DIG[b.charAt(dot + 1) - '0'];
        if (b.length() == 1) return spell(a) + EN[b.charAt(0) - '0'];
        return b.length() >= 4 ? spell(a) + " " + sino(b) : spell(a) + sino(b);
    }
    private static final Pattern SIGN_RE, CODE_AFTER, CODE_BEFORE, PER, PRE_BIG;
    private static final Pattern CHINA = Pattern.compile("중국|위안|인민폐|China|Chinese|CNY|RMB");
    static {
        StringBuilder signs = new StringBuilder();
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (String[] m : MONEY_SIGNS) { MONEY_NAME.put(m[0], m[1]); keys.add(m[0]); }
        keys.sort((a, b) -> b.length() - a.length());
        for (String k : keys) signs.append(Pattern.quote(k)).append('|');
        StringBuilder codes = new StringBuilder();
        for (String[] m : MONEY_CODES) { MONEY_NAME.put(m[0], m[1]); codes.append(codes.length() > 0 ? "|" : "").append(m[0]); }
        SIGN_RE = Pattern.compile("(?<![A-Za-z])(" + signs + "¥)\\s?" + AMOUNT + JOSA);
        CODE_AFTER = Pattern.compile(AMOUNT + "\\s?(" + codes + "|元|円|đ)(?![A-Za-z])" + JOSA);
        CODE_BEFORE = Pattern.compile("(?<![A-Za-z])(" + codes + ")\\s?" + AMOUNT + JOSA);
        java.util.List<String> pk = new java.util.ArrayList<>(PRE.keySet());
        pk.sort((a, b) -> b.length() != a.length() ? b.length() - a.length() : a.compareTo(b));
        StringBuilder pre = new StringBuilder();
        for (String k : pk) pre.append(pre.length() == 0 ? "" : "|").append(Pattern.quote(k));
        PRE_BIG = Pattern.compile("((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?(?:\\s?[조억만천])+)\\s?(" + pre + ")(?![A-Za-z])");
        // 'A/B' 꼴의 '당': 3만 동/kg, $100/t, 500mg/L (js/pron.js의 PER과 같게)
        PER = Pattern.compile("((?:(?:US\\$|\\$|€|£|¥|₩)\\s?)?(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?(?:\\s?[조억만천])*\\s?(?:" + UNIT
                + "|원|달러|동|위안|엔|유로|루피아|루피|바트|헤알|링깃|페소|파운드|" + codes + ")?)\\s?/\\s?(" + UNIT + "|톤|킬로그램|리터|헥타르|배럴|부셸)(?![A-Za-z])");
    }

    // ---- 말하듯 읽기 (주인 2026-12-31): 사건 이름·돈의 크기·비료 성분비·기호. js/pron.js의 prep과 같은 규칙 ----
    private static final Pattern NUM_CHAIN = Pattern.compile("(?<![\\d·])\\d{1,3}(?:\\s?·\\s?\\d{1,3}){2,}(?!\\d)");
    /** 점 없이 쓴 사건 날짜: 419 혁명 → 4·19. 뒤에 사건 말이 올 때만 (419명, 911대는 수) */
    private static final Pattern BARE_EVENT = Pattern.compile("(?<![\\d.,/·-])(419|518|516|610|625|815|911|1212|1026|315)(?=\\s?(?:테러|혁명|민주혁명|항쟁|민주항쟁|민주화\\s?운동|전쟁|참전|군사정변|쿠데타|의거|광복절|기념식|기념일|민주묘지|묘지|정신|유공자))");
    private static final Pattern NPK = Pattern.compile("(?<![\\d.,-])(\\d{1,2})-(\\d{1,2})-(\\d{1,2})(?:-(\\d{1,2}))?(?![\\d-]|\\.\\d)(\\s?(?:포메이션|전형|전술))?");
    private static final Pattern HALF_YEAR = Pattern.compile("(?<![A-Za-z\\d.,])([12])H\\s?'?(\\d{2})(?!\\d)");
    private static final Pattern HALF = Pattern.compile("(?<![A-Za-z\\d.,])([12])H(?=\\s?(?:실적|매출|영업|순이익|전망))");
    private static final Pattern NUMBER_SIGN = Pattern.compile("[#♯](\\d{1,3})(?!\\d|[.,]\\d|[A-Za-z])");
    private static final Pattern COP = Pattern.compile("(?<![A-Za-z])COP-?(\\d{1,2})(?!\\d|[.,]\\d|\\s?[만억조])");
    private static final Pattern D_MINUS = Pattern.compile("(?<![A-Za-z\\d])D-(\\d{1,3})(?!\\d|[.,]\\d|[A-Za-z])");
    private static final Pattern ARROW = Pattern.compile("[ \\t]*(?<![\\d%])([↑↓])(\\d[\\d,]*(?:\\.\\d+)?\\s?(?:%p|%포인트|%|퍼센트포인트|퍼센트|bp|[조억만천]*(?:원|달러|엔|위안|유로|톤|명|포인트)?))");
    /** 큰 수의 단위 → 0의 개수 (js/pron.js의 SCALE) */
    private static final java.util.Map<String, Integer> SCALE = new java.util.LinkedHashMap<>();
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?";
    private static final String GOODS = "톤|킬로그램|킬로|리터|헥타르|에이커|배럴|부셸|파운드|온스|포대|평|마리|근|상자";
    private static final Pattern CASH, SCALED;
    static {
        String[] three = {"K", "k", "thousand", "ribu", "nghìn"}, six = {"M", "m", "mil", "mn", "million", "juta", "triệu"}, nine = {"B", "b", "bn", "billion", "miliar", "tỷ", "tỉ"},
                twelve = {"T", "tn", "trillion", "triliun", "lakh crore", "lakh crores", "lakh cr"}, seven = {"crore", "crores", "cr"};
        for (String k : three) SCALE.put(k, 3);
        for (String k : six) SCALE.put(k, 6);
        for (String k : nine) SCALE.put(k, 9);
        for (String k : twelve) SCALE.put(k, 12);
        for (String k : seven) SCALE.put(k, 7);
        SCALE.put("lakh", 5);
        java.util.List<String> keys = new java.util.ArrayList<>(SCALE.keySet());
        keys.sort((a, b) -> b.length() - a.length());
        String any = String.join("|", keys);
        keys.removeIf(k -> k.length() == 1); // 한 글자(M·B)는 돈 기호 뒤에서만
        String word = String.join("|", keys);
        java.util.List<String> sk = new java.util.ArrayList<>();
        for (String[] m : MONEY_SIGNS) sk.add(m[0]);
        sk.sort((a, b) -> b.length() - a.length());
        StringBuilder signs = new StringBuilder();
        for (String k : sk) signs.append(Pattern.quote(k)).append('|');
        signs.append('¥');
        StringBuilder codes = new StringBuilder();
        for (String[] m : MONEY_CODES) codes.append('|').append(m[0]);
        CASH = Pattern.compile("(?<![A-Za-z])(" + signs + codes + ")\\s?(" + NUMBER + ")(?:\\s?(" + any + ")(?![A-Za-z]))?(?:\\s?[-–~]\\s?(?:" + signs + ")?\\s?(" + NUMBER + ")(?:\\s?(" + any
                + ")(?![A-Za-z]))?)?(\\s?[조억만천])?(?:\\s?/\\s?(" + UNIT + "|" + GOODS + ")(?![A-Za-z]))?" + JOSA);
        SCALED = Pattern.compile("(?<![\\d.,A-Za-z])(" + NUMBER + ")\\s?(" + word + ")(?![A-Za-z])");
    }
    private static final Pattern INDIA = Pattern.compile("(루피\\s?)?(" + NUMBER + ")\\s?(라크\\s?크로(?:르|레|어)|크로(?:르|레|어)|라크(?=\\s|$|[,.]|루피)|(?:lakh crores?|lakh cr|crores?|cr|lakh)(?![A-Za-z]))(\\s?루피)?" + JOSA);
    private static final Pattern SIGN_BACK = Pattern.compile("(" + NUMBER + ")\\s?(€|₫|₽|₺|฿|₴)(?!\\s?\\d)" + JOSA); // 3.50 €, 15,000₫
    // 점이 천 자리, 쉼표가 소수점인 나라 돈: Rp 2.250 → 2250, R$ 3,45 → 3.45, 2.250루피아
    private static final Pattern DOT_BEFORE = Pattern.compile("((?:Rp|R\\$|₫|IDR|VND|BRL|COP|CLP)\\s?)(\\d{1,3}(?:\\.\\d{3})+)(?!\\d)");
    private static final Pattern DOT_AFTER = Pattern.compile("(?<![\\d.,])(\\d{1,3}(?:\\.\\d{3})+)(?=\\s?(?:루피아|헤알|₫|đ|VND|IDR|BRL|동(?=[은을이의에과\\s,.]|$)))");
    private static final Pattern COMMA_DECIMAL = Pattern.compile("((?:Rp|R\\$|₫|€|IDR|VND|BRL)\\s?)(\\d+),(\\d{1,2})(?!\\d)");
    private static final Pattern COMMA_BACK = Pattern.compile("(?<![\\d.,])(\\d+),(\\d{1,2})(?=\\s?(?:€|유로|루피아|헤알))"); // 3,50 €
    private static final Pattern EURO_DOT = Pattern.compile("(€\\s?)(\\d{1,3}(?:\\.\\d{3})+)(?=,\\d{1,2}(?!\\d))|(€\\s?)(\\d{1,3}(?:\\.\\d{3}){2,})(?!\\d)");

    /** 45.2 × 10^9 → '452억', 0.45 × 10^9 → '4억 5000만' */
    static String big(String n, int zeros) {
        String[] x = n.replace(",", "").split("\\.");
        StringBuilder f = new StringBuilder(x.length > 1 ? x[1] : "");
        for (int i = 0; i < zeros; i++) f.append('0');
        String d = (x[0] + f.substring(0, zeros)).replaceAll("^0+", "");
        StringBuilder out = new StringBuilder();
        for (String u : new String[] {"", "만", "억", "조"}) {
            int cut = u.equals("조") ? 0 : Math.max(0, d.length() - 4);
            String g = d.substring(cut).replaceAll("^0+", "");
            d = d.substring(0, cut);
            if (!g.isEmpty()) out.insert(0, g + u + (out.length() > 0 ? " " : ""));
        }
        return out.length() == 0 ? "0" : out.toString();
    }

    /** 나라별 소수 쉼표: 3,50 → 3.5, 1250,00 → 1250 */
    private static String decimal(String b) {
        return Integer.parseInt(b) == 0 ? "" : "." + b.replaceAll("0$", "");
    }

    /** 1/4를 → 사분의 일을 */
    private static final Pattern FRACTION_JOSA = Pattern.compile("(\\d{1,3})분의 (\\d{1,3})(?![\\d.,]\\d|\\d)(?=[을를이가은는과와로])" + JOSA);
    private static final Pattern[] RULE_RES = new Pattern[RULES.length];
    static { for (int i = 0; i < RULES.length; i++) RULE_RES[i] = Pattern.compile(RULES[i][0]); }
    private static final Pattern RULE_TOKEN = Pattern.compile("\\$(\\d)|\\{(en|sino|nat|abc|josa)(\\d)(?:,(\\d))?\\}");

    /** data/pron-rules.json의 바꿈을 차례대로 (js/pron.js의 rules와 같게) */
    private static String rules(String s) {
        for (int i = 0; i < RULES.length; i++) {
            final String to = RULES[i][1];
            s = each(s, RULE_RES[i], g -> each(to, RULE_TOKEN, t -> {
                if (t.group(1) != null) { String v = g.group(Integer.parseInt(t.group(1))); return v == null ? "" : v; }
                String f = t.group(2), v = g.group(Integer.parseInt(t.group(3)));
                if (f.equals("en")) return EN[Integer.parseInt(v)];
                if (f.equals("nat")) return nativeNum(Integer.parseInt(v));
                if (f.equals("abc")) return spell(v);
                return f.equals("josa") ? josa(sino(v), g.group(Integer.parseInt(t.group(4)))) : sino(v);
            }));
        }
        return s;
    }

    static String prep(String s) {
        s = s.replaceAll("[\\u200b-\\u200f\\u2060\\ufeff\\u00ad]", "").replace("⋯", "…").replace("│", "|").replaceAll("[—―]{2,}", ", ");
        s = rules(s);
        s = each(s, NUM_CHAIN, m -> m.group().replaceAll("\\s?·\\s?", ", ")).replaceAll("(\\d월)(?=\\d)", "$1 "); // 9·10·15·21은 하나씩, 12월24일 → 12월 24일
        s = each(s, BARE_EVENT, m -> m.group(1).length() == 3 ? m.group(1).charAt(0) + "·" + m.group(1).substring(1) : m.group(1).substring(0, 2) + "·" + m.group(1).substring(2));
        s = s.replaceAll("(?<![\\d.,/·-])123(?=\\s?(?:비상\\s?계엄|계엄|내란))", "12·3").replaceAll("제주\\s?43(?=\\s?(?:사건|항쟁|희생자|유족|특별법|평화공원))", "제주 4·3");
        s = s.replaceAll("(?<![\\d.,/·-])(?:9[./,]\\s?11|911)(?=\\s?(?:테러|이후|추모|희생자|생존자))", "9·11");
        // 비료 성분비: 15-15-15 → 십오, 십오, 십오. 4-4-2 포메이션은 사사이
        s = each(s, NPK, m -> {
            String f = m.group(5), gap = f != null ? "" : ", ";
            return sino(m.group(1)) + gap + sino(m.group(2)) + gap + sino(m.group(3)) + (m.group(4) != null ? gap + sino(m.group(4)) : "") + (f != null ? f : "");
        });
        // 분기·반기: 2Q 실적 → 2분기, 3Q26 → 26년 3분기, 1H26 → 26년 상반기 (자동차 Q3는 그대로)
        s = s.replaceAll("(?<![A-Za-z\\d.,])([1-4])Q\\s?'?(\\d{2})(?!\\d)", "$2년 $1분기").replaceAll("(?<![A-Za-z\\d.,])([1-4])Q(?![A-Za-z\\d])", "$1분기")
                .replaceAll("(?<![A-Za-z\\d])Q([1-4])(?=\\s?(?:실적|매출|영업|순이익|어닝|성장|가이던스|전망))", "$1분기");
        s = each(s, HALF_YEAR, m -> m.group(2) + "년 " + (m.group(1).equals("1") ? "상" : "하") + "반기");
        s = each(s, HALF, m -> (m.group(1).equals("1") ? "상" : "하") + "반기");
        // #1 → 일 번 (#1위는 1위). COP31 → 콥 삼십일, D-1 → 디 마이너스 일
        s = s.replaceAll("[#♯](?=\\d{1,3}\\s?(?:위|번|호|회|편|화|등))", "");
        s = each(s, NUMBER_SIGN, m -> sino(m.group(1)) + " 번");
        s = each(s, COP, m -> "콥 " + sino(m.group(1)));
        s = each(s, D_MINUS, m -> "디 마이너스 " + sino(m.group(1)));
        s = each(s, ARROW, m -> " " + m.group(2).trim() + (m.group(1).equals("↑") ? " 상승 " : " 하락 ")); // ↓3% → 3% 하락
        s = s.replaceAll("(\\d(?:\\s?[A-Za-z㎡%]{1,3})?)\\s?[×✕]\\s?(?=\\d)", "$1 곱하기 ").replaceAll("(\\d)\\s?÷\\s?(?=\\d)", "$1 나누기 ").replaceAll("[ \\t]*[×✕][ \\t]*", " ");
        // 돈: 크기(B·M·K), 범위(450-460), 나라별 점·쉼표, 당(/톤)
        s = s.replaceAll("(?<![A-Za-z])Rp\\.\\s?(?=\\d)", "Rp ");
        s = each(s, DOT_BEFORE, m -> m.group(1) + m.group(2).replace(".", ""));
        s = each(s, DOT_AFTER, m -> m.group(1).replace(".", ""));
        s = each(s, EURO_DOT, m -> m.group(1) != null ? m.group(1) + m.group(2).replace(".", "") : m.group(3) + m.group(4).replace(".", ""));
        s = each(s, COMMA_DECIMAL, m -> m.group(1) + m.group(2) + decimal(m.group(3)));
        s = each(s, COMMA_BACK, m -> m.group(1) + decimal(m.group(2)));
        final String yen = CHINA.matcher(s).find() ? "위안" : "엔";
        s = each(s, CASH, m -> {
            String c = m.group(1), a = m.group(2), ua = m.group(3), b = m.group(4), ub = m.group(5), ko = m.group(6), per = m.group(7);
            if (ua == null && ub == null && b == null && per == null) return m.group();
            String first = ua != null ? ua : ub, last = ub != null ? ub : ua;
            String amount = scaled(a, b != null ? first : ua) + (b != null ? "에서 " + scaled(b, last) : "") + (ko != null ? ko.trim() : "");
            return josa((per != null ? (UNITS.containsKey(per) ? UNITS.get(per) : per) + "당 " : "") + amount + " " + (c.equals("¥") ? yen : MONEY_NAME.get(c)), m.group(8));
        });
        s = each(s, INDIA, m -> {
            String u = m.group(3);
            int zeros = u.matches("^(?:라크|lakh)\\s?(?:크로|cr).*") ? 12 : u.equals("라크") || u.equals("lakh") ? 5 : 7;
            return josa(big(m.group(2), zeros) + (m.group(1) != null || m.group(4) != null ? " 루피" : ""), m.group(5));
        });
        s = each(s, SCALED, m -> big(m.group(1), SCALE.get(m.group(2))));
        s = each(s, SIGN_BACK, m -> josa(m.group(1) + " " + MONEY_NAME.get(m.group(2)), m.group(3)));
        // 숫자 말과 세는 말을 띄운다: 10만명 → 10만 명, 300여명 → 300여 명, 5만원씩 → 5만 원씩 (붙이면 F1이 뭉갰다)
        return s.replaceAll("(\\d\\s?[십백천만억조]+여?|\\d여)(?=(?:명|개(?!월|국|사|년|소|항|교|층|조)|마리|건(?!설|물|강|축|의|전|조)|가구|곳|장(?!관|기|애|면)|채(?!권)|권|주(?!년|일|간|째)|톤|원|엔(?!진|드|터)|대(?=[를의는도만와씩로\\s,.]|$)))", "$1 ");
    }

    private static String scaled(String n, String unit) {
        return unit == null ? n : big(n, SCALE.get(unit));
    }

    /** 낱말 뒤 조사를 받침에 맞춘다 (ArticleReader도 쓴다: IMF(국제통화기금)가 → 국제통화기금이) */
    static String josa(String word, String p) {
        if (p == null) return word;
        int j = jong(word.charAt(word.length() - 1));
        boolean has = j != 0;
        if (p.equals("으로") || p.equals("로")) return word + (has && j != 8 ? "으로" : "로");
        if (p.equals("을") || p.equals("를")) return word + (has ? "을" : "를");
        if (p.equals("은") || p.equals("는")) return word + (has ? "은" : "는");
        if (p.equals("과") || p.equals("와")) return word + (has ? "과" : "와");
        return word + (has ? "이" : "가");
    }

    static String money(String s) {
        String yen = CHINA.matcher(s).find() ? "위안" : "엔";
        s = moneyPass(s, SIGN_RE, 1, 2, 3, 4, yen);
        s = moneyPass(s, CODE_BEFORE, 1, 2, 3, 4, yen);
        return moneyPass(s, CODE_AFTER, 3, 1, 2, 4, yen);
    }

    private static String moneyPass(String s, Pattern re, int ci, int ni, int ui, int pi, String yen) {
        Matcher m = re.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String c = m.group(ci);
            String w = c.equals("¥") ? yen : c.equals("元") ? "위안" : c.equals("円") ? "엔" : c.equals("đ") ? "동" : MONEY_NAME.get(c);
            w = " " + w; // 돈 이름은 띄어 읽는다 (삼억 호주달러, 만 오천 동)
            String u = m.group(ui) == null ? "" : m.group(ui);
            m.appendReplacement(sb, Matcher.quoteReplacement(josa(m.group(ni) + u + w, m.group(pi))));
        }
        m.appendTail(sb);
        return sb.toString();
    }
    // 날짜 이름(5·18, 9·11)과 숫자·숫자(20·30대, 24·25일)를 가려 읽는다. '20·30대'를 '이십삼영대'로 읽었다 (2026-10-27)
    private static final String EVENT_NOUN = "(?:부동산\\s?)?(?:테러|사태|사건|참사|운동|민주화운동|혁명|항쟁|민주항쟁|전쟁|선언|공동선언|합의|군사합의|대책|조치|총선|대선|지방선거|선거|정상회담|특별법|기념식|기념일|쿠데타|계엄|비상계엄|절(?![가-힣]{2})|만세운동)";
    /** 9.11 테러, 9/11 테러, 9,11 테러 → 9·11 (뒤에 사건 이름이 있을 때만) */
    private static final Pattern EVENT_SEP = Pattern.compile("(?<![\\d.,/])([1-9]|1[0-2])\\s?[./,]\\s?(?=(?:[1-9]|[12]\\d|3[01])(?![\\d%.,])\\s?" + Pron.EVENT_NOUN + ")");
    private static final Pattern EVENT = Pattern.compile("(?<![\\d.])(\\d{1,2})\\s?·\\s?(\\d{1,2})(?!\\d|\\.\\d)(?=(일(?!본|대|부|반|선|자)|월|년(?!대)|분기|학년|층|호선|대)?)");
    /** 3~4월 → 3월에서 4월: 앞 숫자의 단위가 빠져 '삼에서 사월'로 들렸다 (2026-10-27) */
    private static final Pattern RANGE_UNIT = Pattern.compile("(?<![\\d.,])(\\d{1,4})\\s*(?:~|-|에서\\s?)(\\d{1,4})\\s?(개월|월|일|년|시|세|위|차|분기|학년|주|분|초|층|호|점|회|석|종|급)(?=[^가-힣]|$|에|의|은|는|이|가|을|를|도|만|까지|부터|께|쯤|경|간|씩|로)");
    private static final Pattern BIG_UNIT = Pattern.compile("(\\d[만억조천])\\s?(" + UNIT + ")(?![A-Za-z])");
    private static final Pattern FRACTION = Pattern.compile("(?<![\\d/.])(\\d{1,3})/(\\d{1,3})(?![\\d/])");

    private static String sino4(int n) {
        String d = String.format(java.util.Locale.ROOT, "%04d", n);
        StringBuilder out = new StringBuilder();
        String[] u = {"천", "백", "십", ""};
        for (int i = 0; i < 4; i++) {
            int k = d.charAt(i) - '0';
            if (k > 0) out.append(k == 1 && i < 3 ? "" : DIG[k]).append(u[i]);
        }
        return out.toString();
    }

    static String sino(String digits) {
        if (digits.matches("0\\d.*") || digits.length() > 16) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < digits.length(); i++) b.append(i > 0 ? " " : "").append(DIG[digits.charAt(i) - '0']);
            return b.toString();
        }
        if (digits.matches("0+")) return "영";
        java.util.LinkedList<String> parts = new java.util.LinkedList<>();
        String n = digits;
        String[] units = {"", "만", "억", "조"};
        for (int i = 0; !n.isEmpty(); i++) {
            int cut = Math.max(0, n.length() - 4);
            int g = Integer.parseInt(n.substring(cut));
            n = n.substring(0, cut);
            if (g > 0) parts.addFirst((g == 1 && i == 1 ? "" : sino4(g)) + units[i]);
        }
        return String.join(" ", parts);
    }

    /** 한 자리씩: 18 → 일팔 */
    private static String digits1(String b) {
        StringBuilder r = new StringBuilder();
        for (char c : b.toCharArray()) r.append(DIG[c - '0']);
        return r.toString();
    }

    private static final Pattern KOREAN_911 = Pattern.compile("\\s?(?:부동산|대책|조치|합의|선언|총선)");
    private static final Pattern AFTER_EVENT = Pattern.compile("(?:회의|사태|계엄|비상|내란|사건|담화|쿠데타)");
    private static final Pattern AFTER_NAME = Pattern.compile("(?:은|는|이|가|을|를|의|에|로|과|와|도|에서|부터|까지|으로)(?![가-힣])");

    /** a·b 읽기 (js/pron.js의 EVENT와 같게). unit은 뒤에 붙은 일·월·대 같은 말, 없으면 null */
    private static String event(String m, String a, String b, String unit, String rest) {
        int x = Integer.parseInt(a), y = Integer.parseInt(b);
        // 9·11은 미국 사람이 부르는 대로 (주인 2026-12-31). 우리나라 9·11 대책은 구일일
        if (x == 9 && y == 11 && unit == null && !KOREAN_911.matcher(rest).lookingAt()) return "나인 일레븐" + (!rest.isEmpty() && rest.charAt(0) >= '가' && rest.charAt(0) <= '힣' && !AFTER_NAME.matcher(rest).lookingAt() ? " " : "");
        if (unit != null && (x >= 10 || y >= 10)) { // 둘 다 한 자리면 이어 읽는다 (1·2위 일이위, 3·4분기 삼사분기)
            if (unit.equals("대")) {
                if (x % 10 != 0 || y % 10 != 0) return sino(a) + digits1(b); // 10·15대책 같은 이름은 사건 읽기
                return y == x + 10 ? DIG[x / 10] + DIG[y / 10] + "십" : sino(a) + " " + sino(b); // 20·30대 이삼십대, 20·40대 이십 사십대
            }
            return sino(a) + " " + sino(b); // 24·25일 이십사 이십오일, 11·12월 십일 십이월
        }
        if (x == 0 || y == 0 || x > 12 || y > 31) return m; // 날짜가 아니면 그대로 (기호 규칙이 띄어 읽는다)
        if (x >= 10 && y < 10) return sino(a) + " " + DIG[y] + (AFTER_EVENT.matcher(rest).lookingAt() ? " " : ""); // 12·3 십이 삼: 붙이면 123처럼 들린다
        return sino(a) + (y % 10 == 0 || (x == 12 && y == 12) ? sino(b) : digits1(b)); // 5·18 오일팔, 4·10 사십, 12·12 십이십이
    }

    private static String nativeNum(int n) {
        if (n == 20) return "스무";
        return N10[n / 10] + N1[n % 10];
    }

    /** 전각 숫자·기호와 한 글자 단위(㎞·㎏)를 보통 글자로 */
    private static String plain(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '０' && c <= '９' || "％～：＋－．".indexOf(c) >= 0 ? (char) (c - 0xfee0) : c);
        }
        return b.toString().replaceAll("[∼〜]", "~").replace("㎞", "km").replace("㎏", "kg").replace("㎜", "mm").replace("㎝", "cm").replace("㏊", "ha").replace("㎾", "kW").replace("㎿", "MW").replaceAll("[ㆍᆞ‧⋅・･∙•]", "·"); // '9‧11'을 '구 십일'로 읽었다 (2026-10-27)
    }

    static String numbers(String s) {
        s = prep(plain(s)).replaceAll("(?<![A-Za-z])No\\.\\s?(\\d{1,3})(?![\\d.])", "$1위") // 순위: No. 4 → 사위 (2026-11-09)
                .replaceAll("코로나\\s?-?19", "코로나 일구").replaceAll("(?<=[가-힣])-(?=\\d{4}년)", " ").replaceAll("영하\\s?-(?=\\d)", "영하 ").replaceAll("(\\d)\\s?a당", "$1아르당").replaceAll("시속\\s?(\\d[\\d,.]*)\\s?km/h", "$1km/h");
        // 전화번호는 한 자리씩, 0은 '공', 묶음 사이는 쉼: 02-123-4567 → 공이, 일이삼, 사오육칠 (js/pron.js와 같게, 2026-11-23)
        s = each(s, PHONE, m -> tel(m.group(1)) + ", " + tel(m.group(2)) + ", " + tel(m.group(3)));
        s = each(s, PHONE_REP, m -> { // 대표번호 1588-1234. 1950-1960년 같은 해 범위는 두지 않는다
            int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
            return b > a && b - a <= 100 ? m.group() : tel(m.group(1)) + ", " + tel(m.group(2));
        });
        s = each(s, NO_AREA, m -> m.group(1) + tel(m.group(2))); // 국번 없이 1345
        s = each(s, SERVICE, m -> tel(m.group(1))); // 1330 관광통역안내전화 (1500건 전화 상담은 수)
        s = each(s, BOEING, m -> m.group(1) + " " + digits1(m.group(2))); // 보잉 737 → 칠삼칠
        s = each(s, EN_MODEL, m -> m.group(1) + " " + EN[m.group(2).charAt(0) - '0']); // 아이오닉 5 → 아이오닉 파이브
        s = s.replaceAll("(\\d)시(?=\\d)", "$1시 "); // 9시30분 → 9시 30분
        // 오늘(2026-11-26) 원고 점검: 줄임말·띄어쓰기·해외 단위·읽지 않을 번호 (js/pron.js와 같게)
        s = s.replaceAll("(?<=[가-힣])지법(?=[^가-힣]|$|[은는이가을를의에도과와로])", "지방법원").replaceAll("(?<=[가-힣])고법(?=[^가-힣]|$|[은는이가을를의에도과와로])", "고등법원") // 엔진이 '지뻡'으로 읽었다
                .replaceAll("(^|[\\s,(])러(?=\\s|,|$|군|측|정부|외무부|국방부|대통령|산\\s)", "$1러시아").replaceAll("우크라(?!이)", "우크라이나") // 러 도발, 우크라 접경
                .replaceAll("(하루|이틀|사흘|나흘|닷새|열흘|보름|\\d+\\s?(?:년|개월|일|주|시간|분))만에", "$1 만에").replaceAll("(다음|이번)달(?![가-힣])", "$1 달") // 하루 만에, 다음 달
                .replaceAll("(?:,\\s*)?(?<![\\d,.])\\d{9,}(?![\\d,.])", ""); // 채용 공고 번호 같은 긴 일련번호는 읽지 않는다
        final String whole = s;
        s = each(s, PENCE, m -> PENCE_TOPIC.matcher(whole).find() ? m.group(1) + " 펜스" : m.group()); // 43.5p (영국 이야기일 때만)
        // 긴급 전화번호는 한 자리씩: 119 → 일일구 (js/pron.js와 같게, 2026-11-21).
        // 뒤에 신고·구조대 같은 말이 오거나, 신고 이야기인 문장에서 조사(에·로)·쉼표·끝이 올 때만 (114석·119조 원·112달러는 수)
        Matcher em = EMERGENCY.matcher(s);
        StringBuffer ebuf = new StringBuffer();
        boolean topic = EMERGENCY_TOPIC.matcher(s).find();
        while (em.find()) {
            String rest = s.substring(em.end());
            boolean word = EMERGENCY_WORD.matcher(rest).lookingAt();
            boolean bare = EMERGENCY_BARE.matcher(rest).lookingAt() && topic;
            if (!word && !bare) { em.appendReplacement(ebuf, em.group()); continue; }
            StringBuilder d = new StringBuilder();
            for (char c : em.group().toCharArray()) d.append(DIG[c - '0']);
            if (!rest.isEmpty() && rest.charAt(0) >= '가' && rest.charAt(0) <= '힣' && !EMERGENCY_JOSA.matcher(rest).lookingAt()) d.append(' ');
            em.appendReplacement(ebuf, d.toString());
        }
        em.appendTail(ebuf);
        s = ebuf.toString();
        // 세대 묶음: 2030세대 → 이공삼공 세대. 뒤 숫자가 더 클 때만, 아파트 '1050세대 규모'는 수
        Matcher gm = GENERATION.matcher(s);
        StringBuffer gbuf = new StringBuffer();
        while (gm.find()) {
            int a = gm.group(1).charAt(0) - '0', b = gm.group(2).charAt(0) - '0';
            gm.appendReplacement(gbuf, b > a ? DIG[a] + "공" + DIG[b] + "공 " : gm.group());
        }
        gm.appendTail(gbuf);
        s = gbuf.toString();
        // 5·18, 6·25, 10·15 대책처럼 날짜로 이름 붙인 일은 오일팔, 육이오, 십일오로
        s = EVENT_SEP.matcher(s).replaceAll("$1·");
        Matcher e = EVENT.matcher(s);
        StringBuffer eb = new StringBuffer();
        while (e.find()) e.appendReplacement(eb, Matcher.quoteReplacement(event(e.group(), e.group(1), e.group(2), e.group(3), s.substring(e.end()))));
        e.appendTail(eb);
        s = eb.toString();
        e = PRE_BIG.matcher(s); // 하루 200만 배럴: 앞에 붙는 말은 숫자 전체 앞에 (js/pron.js와 같게)
        eb = new StringBuffer();
        while (e.find()) e.appendReplacement(eb, Matcher.quoteReplacement(PRE.get(e.group(2)) + " " + e.group(1) + " " + UNITS.get(e.group(2))));
        e.appendTail(eb);
        s = eb.toString();
        // 480만 t, 132만ha처럼 만·억 뒤의 단위
        e = BIG_UNIT.matcher(s);
        eb = new StringBuffer();
        while (e.find()) e.appendReplacement(eb, Matcher.quoteReplacement(e.group(1) + " " + UNITS.get(e.group(2))));
        e.appendTail(eb);
        s = eb.toString();
        Matcher per = PER.matcher(s);
        StringBuffer pb = new StringBuffer();
        while (per.find()) per.appendReplacement(pb, Matcher.quoteReplacement((UNITS.containsKey(per.group(2)) ? UNITS.get(per.group(2)) : per.group(2)) + "당 " + per.group(1).trim()));
        per.appendTail(pb);
        s = pb.toString();
        s = s.replaceAll("(\\d)([만억조])(?=\\d)", "$1$2 "); // 2만6224 → 2만 6224: 붙여 넘기면 F1이 단위 글자를 빼먹었다 (2026-10-21)
        s = s.replaceAll("(\\d{4})\\s?[.\\-/]\\s?(\\d{1,2})\\s?[.\\-/]\\s?(\\d{1,2})(?!\\d)\\.?", "$1년 $2월 $3일");
        Matcher m = TIME.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int mm = Integer.parseInt(m.group(2));
            m.appendReplacement(sb, Integer.parseInt(m.group(1)) + "시" + (mm > 0 ? " " + mm + "분" : ""));
        }
        m.appendTail(sb);
        s = sb.toString();
        s = money(s);
        s = s.replaceAll("(?<![^\\s(])\\+(?=\\d)", "플러스 ").replaceAll("±\\s?(?=\\d)", "플러스마이너스 ");
        s = s.replaceAll("([1-4])/4\\s?분기", "$1분기");
        s = FRACTION.matcher(s).replaceAll("$2분의 $1");
        s = each(s, FRACTION_JOSA, x -> x.group(1) + "분의 " + josa(sino(x.group(2)), x.group(3)));
        m = RANGE.matcher(s);
        sb = new StringBuffer();
        while (m.find()) {
            int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
            String sp = m.group(3), c = m.group(4);
            String r = b == a + 1 && a >= 1 && a < ROUGH.length ? ROUGH[a] + sp + c : m.group(1) + sp + c + "에서 " + m.group(2) + sp + c;
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        s = sb.toString();
        s = RANGE_UNIT.matcher(s).replaceAll("$1$3에서 $2$3"); // 3~4월 삼월에서 사월
        // 경기 점수: 31-24로 꺾었다 → 삼십일 대 이십사로 (js/pron.js와 같게, 2026-11-09)
        s = s.replaceAll("(?<![\\d.-])(\\d{1,3})-(\\d{1,3})(?=\\s?(?:으로|로)?\\s?(?:꺾|이기|이겨|이겼|승리|패배|패했|졌|제압|눌|격파|대파|완파|역전|따돌|비기|비겼|앞서|뒤졌|리드))", "$1 대 $2");
        s = s.replaceAll("(\\d)\\s*~\\s*(?=\\d)", "$1에서 ").replaceAll("(\\d)-(?=\\d)", "$1에서 ").replaceAll("(\\d)\\s?:\\s?(?=\\d)", "$1 대 ");
        m = NUM.matcher(s);
        sb = new StringBuffer();
        while (m.find()) {
            String minus = m.group(1), num = m.group(2), frac = m.group(3), unit = m.group(4);
            String digits = num.replace(",", "");
            String rest = s.substring(m.end());
            String before = s.substring(Math.max(0, m.start() - 2), m.start());
            boolean bare = minus == null && frac == null && unit == null && !num.contains(",") && !before.matches("(?s).*제\\s?");
            int n = digits.length() <= 9 ? Integer.parseInt(digits) : Integer.MAX_VALUE;
            String out = null;
            if (bare && n >= 1 && n <= 99) {
                if (rest.matches("(?s)^\\s?번째.*")) out = n == 1 ? "첫 " : nativeNum(n) + " ";
                else if (rest.matches("(?s)^\\s?달(?!러).*") && (n == 3 || n == 4)) out = n == 3 ? "석 " : "넉 ";
                else if (NATIVE.matcher(rest).find() && !(n > 20 && rest.matches("(?s)^\\s?시간.*")) && !(n > 10 && rest.matches("(?s)^\\s?배.*")) && !(n > 20 && rest.matches("(?s)^\\s?(?:건|농가|골|편|발).*"))) out = nativeNum(n) + " ";
                else if (n % 10 != 0 && DAE.matcher(rest).find()) out = nativeNum(n) + " ";
                else if (n <= 12 && CLOCK.matcher(rest).find()) out = nativeNum(n) + " ";
            }
            if (out == null && bare && rest.startsWith("월") && (n == 6 || n == 10)) out = n == 6 ? "유" : "시";
            if (out == null && bare && n == 1 && rest.matches("(?s)^[십백천만].*")) out = "";
            if (out == null) {
                out = sino(digits);
                if (frac != null) {
                    frac = frac.replaceAll("0+$", ""); // 93.60달러 → 구십삼쩜육
                    if (frac.isEmpty()) frac = "0";
                    StringBuilder f = new StringBuilder();
                    for (int i = 0; i < frac.length(); i++) f.append(DIG[frac.charAt(i) - '0']);
                    out += "쩜" + f;
                }
                if (minus != null) out = (unit != null && unit.matches(".*[℃°].*") ? "영하 " : "마이너스 ") + out;
                if ("km/h".equals(unit)) out = "시속 " + out;
                if ("m/s".equals(unit)) out = "초속 " + out;
                if (unit != null && PRE.containsKey(unit)) out = PRE.get(unit) + " " + out;
                if (unit != null) out += " " + UNITS.get(unit);
                else if (SPACE_BEFORE.matcher(rest).lookingAt() || (n >= 100 && DAE.matcher(rest).find())) out += " "; // 백 명, 육천이백이십사 명: 숫자 말과 세는 말을 띄운다
                if (rest.startsWith("일이") && out.endsWith("일")) out += "\u2060"; // 1일이었다: '일일이[일리리]' 규칙에 걸리지 않게 (say가 지운다)
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(out));
        }
        m.appendTail(sb);
        // 숫자 말과 돈 단위 사이를 띄운다: 육십육억달러 → 육십육억 달러, 이천억원 → 이천억 원 (js/pron.js의 moneyGap과 같게, 2026-11-23)
        return sb.toString().replaceAll("([일이삼사오육칠팔구십백천만억조])(달러|유로|위안|파운드|루피아|루피|바트|헤알|링깃|페소)", "$1 $2")
                .replaceAll("(?<!지)([십백천만억조])(원|엔)(?=[을를이가은는도만에의과와로,.\\s]|으로|$)", "$1 $2");
    }

    // 괄호 뒤에 조사가 붙으면 괄호째 지운다(조사만 떨어져 들렸다), 큰따옴표 인용 앞은 쉰다, 짧은 가운뎃점 나열은 붙이거나 띄운다 (2026-10-27)
    private static final Pattern PAREN_JOSA = Pattern.compile("[ \\t]*\\([^()]{1,30}\\)(?=(?:은|는|이|가|을|를|의|에서|에|으로|로|과|와|도|만)(?![가-힣]))"); // 쌀값(80kg 기준)은 → 쌀값은
    private static final Pattern QUOTE_OPEN = Pattern.compile("([^\\s\"“(,])(?<!이른바|소위|일명|이름하여)[ \\t]+[\"“](?=[^\"“”]{12,}[\"”](?!는|란|라는|이라는|이란|던))"); // 이 회장은 "…" → 이 회장은, …
    private static final Pattern QUOTE_NEXT = Pattern.compile("[\"”](이?라며|며|면서|라면서|고)[ \\t]+[\"“]"); // …있다"며 "냄새… → 있다며, 냄새
    private static final Pattern DOT_LIST = Pattern.compile("([가-힣]+)((?:[ \\t]*·[ \\t]*[가-힣]+)+)(?=([ \\t]+[가-힣]+)?)");
    private static final Pattern DOT_LIST_NOT = Pattern.compile("[ \\t]+(?:등|및|또는|가운데|중)");
    private static final Pattern DOT_LIST_JOSA = Pattern.compile("(?:은|는|이|가|을|를|에|와|과|도|만|로|서|지|터)$");
    private static final Pattern TILDE = Pattern.compile("(?<=\\S)[ \\t]*~[ \\t]*(?=\\S)"); // 서울~부산 서울에서 부산

    /** 가운뎃점 나열: 한 음절 약칭은 붙이고(한미일), 뒤 명사를 꾸미는 짧은 나열은 띄우고(법적 제도적 걸림돌), 나머지는 쉼표로 (뒤에서) */
    private static String dotList(String s) {
        Matcher m = DOT_LIST.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            java.util.List<String> items = new java.util.ArrayList<>();
            items.add(m.group(1));
            String[] rest = m.group(2).split("·", -1);
            for (int i = 1; i < rest.length; i++) items.add(rest[i].trim());
            boolean shortHeads = true;
            for (int i = 0; i < items.size() - 1; i++) if (items.get(i).length() != 1) shortHeads = false;
            String r = m.group();
            if (shortHeads) r = String.join("", items); // 한·미·일 한미일, 농·축협 농축협
            else {
                String last = items.get(items.size() - 1).replaceAll("의$", "");
                boolean small = items.size() <= 3;
                for (String x : items) if (x.length() > 4) small = false;
                String next = m.group(3);
                if (small && next != null && !DOT_LIST_NOT.matcher(next).matches() && !DOT_LIST_JOSA.matcher(last).find()) r = String.join(" ", items); // 법적·제도적 걸림돌
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static String symbols(String s) {
        s = PAREN_JOSA.matcher(s).replaceAll("");
        s = QUOTE_OPEN.matcher(s).replaceAll("$1, ");
        s = QUOTE_NEXT.matcher(s).replaceAll("$1, ");
        s = dotList(s);
        s = TILDE.matcher(s).replaceAll("에서 ");
        s = s.replaceAll("(^|[ \\t])#[^\\s#]+", "$1"); // 해시태그(#shorts)는 읽지 않는다 (js/pron.js와 같게, 2026-11-26)
        s = s.replaceAll("(?<=\\S)[ \\t]+[-–—][ \\t]+(?=\\S)", ", "); // 띄어 쓴 줄표는 쉼: '뚝 - 머니투데이'가 붙어 들렸다
        s = s.replaceAll("[“”\"‘’'`「」『』《》〈〉<>\\[\\]【】※\\u1100-\\u11ff]", "").replaceAll("[()]", ", ").replaceAll("…|\\.{2,}", ", ").replaceAll("[ \\t]*[:：;][ \\t]*", ", ");
        s = s.replaceAll("[ \\t]*↑(?=[가-힣]{2})", " 상승 ").replaceAll("[ \\t]*↓(?=[가-힣]{2})", " 하락 ").replaceAll("[ \\t]*↑", " 상승").replaceAll("[ \\t]*↓", " 하락").replaceAll("[▲▼△▽▶▷►◀◁◆◇■□●○◎★☆→←↔⇒⇨▸▪]", ", ").replaceAll("(?<![A-Za-z0-9_])[vV][sS](?![A-Za-z0-9_])\\.?", " 대 ");
        s = s.replaceAll("[ \\t]*[|/·丨｜][ \\t]*", ", ").replace("&", " 앤 ").replace("%", " 퍼센트").replaceAll("[#*=^_~+@]", " ").replaceAll("(?<=\\S)[ \\t]*-[ \\t]*(?=\\S)", " ");
        s = s.replaceAll("[ \\t]*,(?:[ \\t]*,)*[ \\t]*", ", ").replaceAll(",[ \\t]*([.?!])", "$1").replaceAll("([?!])[ \\t]*,", "$1").replaceAll("[ \\t]{2,}", " ").replaceAll("(?m)^[ \\t,]+|[ \\t,]+$", "");
        return s;
    }
}
