#!/usr/bin/env node
// 우리말 기사에 남은 외국 이름을 읽는 소리표를 만든다: android/app/src/main/assets/foreign.bin (gzip한 '낱말\t소리' 줄, 낱말 차례)
//   낱말      영어 발음사전(CMU Pronouncing Dictionary)의 실제 소리를 한글로 (tools/f1bench/arpabet.js) + 아래 손으로 고친 이름
//   v:음절    베트남어 음절 (tools/names.js의 외래어 표기법 규칙). 성조·부호를 뗀 꼴도
//   p:음절    중국어 병음 음절
// 폰(Foreign.java)과 서버(tools/f1bench/foreign.js)가 같은 파일을 읽는다. 사전 파일이 있는 PC에서만 다시 만든다:
//   node tools/foreign-table.js <cmudict 파일>     (nltk의 corpora/cmudict/cmudict. 사용 조건은 data/cmudict-license.txt)
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { han } = require('./f1bench/arpabet.js');
const names = require('./names.js');

const OUT = path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'assets', 'foreign.bin');

// 굳은 표기가 규칙과 다른 이름·낱말 (국립국어원 외래어 표기 용례)
const FIXED = `elizabeth 엘리자베스|stephanie 스테파니|montgomery 몽고메리|christopher 크리스토퍼|joseph 조지프|jacob 제이컵|alexander 알렉산더|vincent 빈센트|russell 러셀|bobby 바비|bob 밥|rob 롭|
gabriel 가브리엘|samuel 새뮤얼|juan 후안|jose 호세|carlos 카를로스|luis 루이스|pedro 페드로|diego 디에고|jorge 호르헤|javier 하비에르|miguel 미겔|antonio 안토니오|francisco 프란시스코|fernando 페르난도|ricardo 리카르도|eduardo 에두아르도|
garcia 가르시아|martinez 마르티네스|rodriguez 로드리게스|hernandez 에르난데스|lopez 로페스|gonzalez 곤살레스|perez 페레스|sanchez 산체스|ramirez 라미레스|torres 토레스|flores 플로레스|rivera 리베라|gomez 고메스|diaz 디아스|silva 시우바|santos 산투스|costa 코스타|
mohammed 모하메드|muhammad 무함마드|mohamed 모하메드|ahmed 아메드|ali 알리|hassan 하산|hussein 후세인|ibrahim 이브라힘|abdullah 압둘라|omar 오마르|fatima 파티마|khan 칸|kumar 쿠마르|singh 싱|sharma 샤르마|gupta 굽타|modi 모디|gandhi 간디|rao 라오|reddy 레디|das 다스|ram 람|raj 라지|shah 샤|roy 로이|krishna 크리슈나|
organization 오거나이제이션|organisation 오거나이제이션|technology 테크놀로지|engineering 엔지니어링|economic 이코노믹|economics 이코노믹스|economy 이코노미|development 디벨롭먼트|professor 프로페서|production 프로덕션|product 프로덕트|products 프로덕츠|project 프로젝트|program 프로그램|process 프로세스|protocol 프로토콜|
environmental 인바이런멘털|environment 인바이런먼트|management 매니지먼트|manager 매니저|marketing 마케팅|department 디파트먼트|government 거번먼트|corporation 코퍼레이션|cooperation 코퍼레이션|cooperative 코오퍼러티브|operation 오퍼레이션|operations 오퍼레이션스|
africa 아프리카|african 아프리칸|america 아메리카|american 아메리칸|asian 아시안|pacific 퍼시픽|atlantic 애틀랜틱|australian 오스트레일리안|canadian 캐나디안|european 유러피언|indian 인디언|chinese 차이니스|japanese 재패니스|korean 코리안|russian 러시안|brazilian 브라질리언|philadelphia 필라델피아|washington 워싱턴|arizona 애리조나|alabama 앨라배마|arkansas 아칸소|illinois 일리노이|indiana 인디애나|iowa 아이오와|kansas 캔자스|louisiana 루이지애나|michigan 미시간|minnesota 미네소타|missouri 미주리|montana 몬태나|nebraska 네브래스카|nevada 네바다|oklahoma 오클라호마|oregon 오리건|pennsylvania 펜실베이니아|dakota 다코타|carolina 캐롤라이나|tennessee 테네시|utah 유타|virginia 버지니아|wisconsin 위스콘신|wyoming 와이오밍|florida 플로리다|georgia 조지아|hawaii 하와이|idaho 아이다호|maine 메인|maryland 메릴랜드|massachusetts 매사추세츠|mississippi 미시시피|ohio 오하이오|ontario 온타리오|quebec 퀘벡|alberta 앨버타|manitoba 매니토바|saskatchewan 서스캐처원|vancouver 밴쿠버|toronto 토론토|montreal 몬트리올|sydney 시드니|melbourne 멜버른|chicago 시카고|houston 휴스턴|dallas 댈러스|atlanta 애틀랜타|seattle 시애틀|denver 덴버|detroit 디트로이트|miami 마이애미|boston 보스턴|orlando 올랜도|
romania 루마니아|ukraine 우크라이나|morocco 모로코|algeria 알제리|tunisia 튀니지|egypt 이집트|ethiopia 에티오피아|ghana 가나|tanzania 탄자니아|uganda 우간다|zambia 잠비아|senegal 세네갈|cameroon 카메룬|angola 앙골라|peru 페루|chile 칠레|colombia 콜롬비아|ecuador 에콰도르|mexico 멕시코|cuba 쿠바|iran 이란|iraq 이라크|syria 시리아|lebanon 레바논|jordan 요르단|yemen 예멘|oman 오만|kuwait 쿠웨이트|nepal 네팔|spain 스페인|portugal 포르투갈|greece 그리스|sweden 스웨덴|norway 노르웨이|finland 핀란드|denmark 덴마크|poland 폴란드|hungary 헝가리|austria 오스트리아|switzerland 스위스|belgium 벨기에|ireland 아일랜드|kazakhstan 카자흐스탄|uzbekistan 우즈베키스탄|
ammonia 암모니아|ammonium 암모늄|nitrogen 니트로겐|phosphorus 포스포러스|potassium 포타슘|potash 포타시|calcium 칼슘|magnesium 마그네슘|sulphur 설퍼|sulfur 설퍼|silicon 실리콘|boron 보론|zinc 징크|humic 휴믹|amino 아미노|protein 프로테인|enzyme 엔자임|bacteria 박테리아|biological 바이올로지컬|biology 바이올로지|agronomy 애그로노미|agronomist 애그로노미스트|horticulture 호티컬처|irrigation 이리게이션|drought 드라우트|soybean 소이빈|soybeans 소이빈스|corn 콘|wheat 휘트|
algorithm 알고리즘|robot 로봇|robotics 로보틱스|internet 인터넷|digital 디지털|video 비디오|radio 라디오|studio 스튜디오|camera 카메라|model 모델|models 모델스|agent 에이전트|agents 에이전츠|analysis 애널리시스|analytics 애널리틱스|cyber 사이버|hybrid 하이브리드|premium 프리미엄|standard 스탠더드|special 스페셜|festival 페스티벌|central 센트럴|control 컨트롤|dollar 달러|index 인덱스|future 퓨처|futures 퓨처스|gallery 갤러리|hospital 호스피털|hotel 호텔|message 메시지|million 밀리언|billion 빌리언|trillion 트릴리언|museum 뮤지엄|music 뮤직|orange 오렌지|original 오리지널|police 폴리스|politics 폴리틱스|private 프라이빗|public 퍼블릭|recipe 레시피|region 리전|regional 리저널|salad 샐러드|sauce 소스|season 시즌|shopping 쇼핑|signal 시그널|silicon 실리콘|social 소셜|software 소프트웨어|hardware 하드웨어|ceramic 세라믹|ceramics 세라믹스|supreme 슈프림|super 슈퍼|target 타깃|theater 시어터|theatre 시어터|total 토털|tower 타워|travel 트래블|unicorn 유니콘|universal 유니버설|vaccine 백신|valley 밸리|version 버전|victory 빅토리|village 빌리지|vision 비전|vitamin 비타민|
about 어바웃|again 어게인|alone 얼론|along 얼롱|across 어크로스|around 어라운드|another 어나더|alert 얼러트|apart 어파트|apartment 아파트먼트|academy 아카데미|american 아메리칸|apollo 아폴로|amazon 아마존|arena 아레나|alaska 알래스카|agenda 어젠다|attack 어택|access 액세스|account 어카운트|accounts 어카운츠|accounting 어카운팅|action 액션|active 액티브|advance 어드밴스|advanced 어드밴스트|advisory 어드바이저리|advisor 어드바이저|advisors 어드바이저스|affairs 어페어스|ahead 어헤드|align 얼라인|allied 얼라이드|ally 앨라이|approval 어프루벌|assembly 어셈블리|assets 애셋츠|asset 애셋|association 어소시에이션|associates 어소시에이츠|associate 어소시에이트|assistant 어시스턴트|attorney 어토니|authority 오소리티|authorities 오소리티스|available 어베일러블|average 애버리지|award 어워드|away 어웨이|awareness 어웨어니스|agree 어그리|agreement 어그리먼트|amendment 어멘드먼트|announce 어나운스|apply 어플라이|appeal 어필|approach 어프로치|arrival 어라이벌|arrive 어라이브|assess 어세스|assessment 어세스먼트|assist 어시스트|assurance 어슈어런스|assume 어숨|attend 어텐드|attention 어텐션|avenue 애비뉴|avoid 어보이드|
is 이즈|was 워즈|his 히즈|has 해즈|as 애즈|these 디즈|those 도즈|does 더즈|your 유어|you 유|ours 아워스|web 웹|job 잡|jobs 잡스|pub 펍|lab 랩|labs 랩스|hub 허브|grab 그랩|crab 크랩|tab 탭|cab 캡|blog 블로그|big 빅|bag 백|dog 도그|good 굿|hot 핫|log 로그|
supermarket 슈퍼마켓|wiki 위키|wikipedia 위키피디아|military 밀리터리|charolais 샤롤레|duet 듀엣|saudia 사우디아|ng 응|re 리|rs 루피|rp 루피아|lakh 라크|crore 크로르|crores 크로르|kharif 카리프|rabi 라비|urad 우라드|tur 투르|moong 뭉|paddy 패디|mandi 만디|kisan 키산|krishi 크리시|yojana 요자나|pradhan 프라단|mantri 만트리|
vietcombank 비엣콤뱅크|vietinbank 비엣인뱅크|agribank 아그리뱅크|techcombank 테크콤뱅크|vingroup 빈그룹|vinfast 빈패스트|vinamilk 비나밀크|petrovietnam 페트로베트남|petani 프타니|pupuk 푸푹|sawit 사윗|beras 브라스|padi 파디|
nitrogen 나이트로젠|hydrogen 하이드로젠|problem 프라블럼|problems 프라블럼스|fortinet 포티넷|genting 겐팅|syngenta 신젠타|koppert 코퍼트|bacillus 바실러스|wilmar 윌마|gojek 고젝|danang 다낭|gujarat 구자라트|maharashtra 마하라슈트라|haryana 하리아나|pradesh 프라데시|uttar 우타르|madhya 마디아|andhra 안드라|mekong 메콩|bihar 비하르|kerala 케랄라|tamil 타밀|nadu 나두|assam 아삼|
petronas 페트로나스|pertamina 프르타미나|prabowo 프라보워|subianto 수비안토|joko 조코|widodo 위도도|suharto 수하르토|jakarta 자카르타|surabaya 수라바야|java 자바|sumatra 수마트라|
macron 마크롱|emmanuel 에마뉘엘|friedrich 프리드리히|merz 메르츠|scholz 숄츠|giorgia 조르자|ursula 우르줄라|leyen 라이엔|volodymyr 볼로디미르|zelensky 젤렌스키|zelenskyy 젤렌스키|zelenskiy 젤렌스키|putin 푸틴|vladimir 블라디미르|sergei 세르게이|inacio 이나시우|lula 룰라|luiz 루이스|grosso 그로수|paulo 파울루|janeiro 자네이루|minas 미나스|gerais 제라이스|parana 파라나|goias 고이아스|bahia 바이아|brasil 브라질|brasilia 브라질리아|joao 주앙|fernandes 페르난지스|oliveira 올리베이라|pereira 페레이라|souza 소자|sousa 소자|bolsonaro 보우소나루|milei 밀레이|
monde 몽드|figaro 피가로|paris 파리|lyon 리옹|nutrien 뉴트리엔|sundar 순다르|huang 황|jensen 젠슨|elon 일론|abdul 압둘|al 알|karim 카림|jazeera 자지라|ngozi 은고지|jayce 제이스|cryptography 크립토그래피|
shigeru 시게루|salman 살만|hun 훈|manet 마네트|charnvirakul 찬위라꾼|sheinbaum 셰인바움|claudia 클라우디아|gustavo 구스타보|petro 페트로|abiy 아비|yong 용|ho 호|kim 김|choi 최|gogh 고흐|xinhua 신화|chouhan 차우한|albanese 앨버니지|inacio 이나시우|jae 재|myung 명|jung 정|seok 석|young 영|hyun 현|won 원|joon 준|soo 수|hee 희|bo 보|nong 농|nghiep 응이엡`;

// 부호를 뗀 베트남 음절은 여러 낱말이 겹친다: 이름에 자주 나오는 쪽으로
const VI_PLAIN = `nguyen=Nguyễn|tran=Trần|pham=Phạm|hoang=Hoàng|huynh=Huỳnh|phan=Phan|vu=Vũ|vo=Võ|dang=Đặng|bui=Bùi|do=Đỗ|ho=Hồ|ngo=Ngô|duong=Dương|ly=Lý|dinh=Đình|dao=Đào|truong=Trường|doan=Đoàn|luong=Lương|trinh=Trịnh|le=Lê|van=Văn|thi=Thị|duc=Đức|dung=Dũng|duy=Duy|dan=Dân|dieu=Diệu|diem=Diễm|dat=Đạt|dai=Đại|dong=Đông|dien=Điện|da=Đà|den=Đen|di=Đi|diep=Điệp|dau=Dầu|du=Dư|an=An|anh=Anh|minh=Minh|hung=Hùng|cuong=Cường|tuan=Tuấn|xuan=Xuân|quan=Quân|luan=Luân|can=Cần|son=Sơn|tien=Tiến|viet=Việt|thanh=Thành|long=Long|nam=Nam|ngoc=Ngọc|phuong=Phương|huong=Hương|lan=Lan|linh=Linh|mai=Mai|hoa=Hoa|hai=Hải|ha=Hà|binh=Bình|phuc=Phúc|phu=Phú|quang=Quang|quoc=Quốc|trong=Trọng|trung=Trung|tung=Tùng|tu=Tú|thu=Thu|thuy=Thủy|thao=Thảo|thang=Thắng|tho=Thọ|tam=Tâm|tan=Tân|tay=Tây|nhat=Nhật|nga=Nga|ngan=Ngân|nghia=Nghĩa|nhu=Như|nhung=Nhung|khanh=Khánh|khoa=Khoa|kien=Kiên|kim=Kim|lam=Lâm|loc=Lộc|loan=Loan|ky=Kỳ|giang=Giang|gia=Gia|chau=Châu|chi=Chi|chinh=Chính|cong=Công|bac=Bắc|bao=Bảo|bach=Bạch|be=Bé|cao=Cao|vinh=Vinh|vuong=Vượng|yen=Yên|y=Ý|hien=Hiền|hieu=Hiếu|hoai=Hoài|hong=Hồng|hue=Huệ|huy=Huy|manh=Mạnh|my=Mỹ|sy=Sỹ|si=Sĩ|tri=Trí|triet=Triết|uyen=Uyên|sang=Sáng|sinh=Sinh|soc=Sóc|ben=Bến|tre=Tre|lai=Lai|lao=Lào|cai=Cai|ca=Cà|mau=Mau|kon=Kon|tum=Tum|gon=Gòn|sai=Sài|noi=Nội|mekong=Mekong|to=Tô|thong=Thông|toan=Toàn|ninh=Ninh|nhan=Nhân|phat=Phát|phong=Phong|tin=Tín|trang=Trang|tuyet=Tuyết|hau=Hậu|hanh=Hạnh|hoi=Hội|khai=Khải|khang=Khang|lieu=Liễu|thach=Thạch|thai=Thái|thien=Thiện|tinh=Tĩnh|ton=Tôn|tuyen=Tuyến|huu=Hữu|luu=Lưu|nong=Nông|nghe=Nghệ|an=An|ba=Bà|ria=Rịa|tau=Tàu|vung=Vũng`;

function english(file) {
  const m = new Map();
  for (const line of fs.readFileSync(file, 'latin1').split('\n')) {
    const a = line.trim().split(/\s+/); // WORD 1 W ER1 D
    if (a.length < 3 || a[1] !== '1' || !/^[A-Z]{2,}$/.test(a[0])) continue;
    const w = a[0].toLowerCase();
    if (!m.has(w)) m.set(w, han(w, a.slice(2)));
  }
  for (const x of FIXED.replace(/\n/g, '').split('|')) { const [w, s] = x.split(' '); if (w && s) m.set(w, s); }
  return m;
}

const strip = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').normalize('NFC').replace(/đ/g, 'd');
function vietnamese(m) {
  const on = ['', 'b', 'c', 'ch', 'd', 'đ', 'g', 'gh', 'gi', 'h', 'k', 'kh', 'l', 'm', 'n', 'ng', 'ngh', 'nh', 'p', 'ph', 'qu', 'r', 's', 't', 'th', 'tr', 'v', 'x'];
  const vow = 'a ă â e ê i o ô ơ u ư y ai ao au ay âu ây eo êu ia iu oa oă oe oi ôi ơi ua uâ uê ui uô uơ uy ưa ưi ươ ưu iê yê iêu yêu oai oay uây uôi ươi ươu uyê oeo'.split(' ');
  const plain = new Map();
  for (const a of on) for (const v of vow) for (const c of ['', 'c', 'ch', 'm', 'n', 'ng', 'nh', 'p', 't']) {
    if (a === 'qu' && /^u/.test(v)) continue;
    const w = a + v + c, s = names.vi(w);
    if (!s) continue;
    m.set(`v:${w}`, s);
    const p = strip(w);
    if (!plain.has(p) || /^đ/.test(w)) plain.set(p, s);
  }
  for (const x of VI_PLAIN.split('|')) { const [p, w] = x.split('='); const s = names.vi(w); if (s) plain.set(p, s); }
  for (const [p, s] of plain) m.set(`v:${p}`, m.get(`v:${p}`) && !VI_PLAIN.includes(`${p}=`) && !/^d/.test(p) ? m.get(`v:${p}`) : s);
}

function build(file) {
  const m = english(file);
  vietnamese(m);
  for (const [w, s] of Object.entries(names.PY)) m.set(`p:${w}`, s);
  const rows = [...m].map(([w, s]) => `${w}\t${s}`).sort((a, b) => Buffer.compare(Buffer.from(a), Buffer.from(b))); // 바이트 차례: 폰이 이분 찾기를 한다
  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, zlib.gzipSync(rows.join('\n') + '\n', { level: 9 }));
  return rows.length;
}

if (require.main === module) {
  if (!process.argv[2]) { console.error('쓰기: node tools/foreign-table.js <cmudict 파일>'); process.exit(1); }
  console.log(`소리표 ${build(process.argv[2])}줄 · ${fs.statSync(OUT).size}바이트`);
}
module.exports = { build };
