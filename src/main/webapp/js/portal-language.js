(() => {
  'use strict';

  const LANGUAGE_KEY = 'sinchai-shell-language';
  const serviceUrl = new URL('../language-service', document.currentScript.src);
  const textState = new WeakMap();
  const attributeState = new WeakMap();
  const translations = { en: new Map(), hi: new Map(), mr: new Map() };
  const builtIn = `
Workspace|कार्यस्थल|कार्यस्थळ
Map|मानचित्र|नकाशा
Water Requests|जल अनुरोध|पाण्याच्या मागण्या
Water Entitlement|जल आवंटन|पाणी हक्क
Release Cycles|जल वितरण चक्र|पाणी सोडण्याची चक्रे
Saved release cycles|सहेजे गए जल वितरण चक्र|जतन केलेली पाणी सोडण्याची चक्रे
WUA-wise release tracking|WUA-वार जल वितरण विवरण|WUA-निहाय पाणी सोडण्याचा तपशील
All cycles|सभी चक्र|सर्व चक्रे
WUA-wise tracking|WUA-वार विवरण|WUA-निहाय तपशील
Ask SinchAI|SinchAI से पूछें|SinchAI ला विचारा
Sign in|साइन इन करें|साइन इन करा
Logout|लॉग आउट|बाहेर पडा
English|अंग्रेज़ी|इंग्रजी
Season|मौसम|हंगाम
SEASON|मौसम|हंगाम
All seasons|सभी मौसम|सर्व हंगाम
Select season|मौसम चुनें|हंगाम निवडा
Choose a season|मौसम चुनें|हंगाम निवडा
Kharif|खरीफ|खरीप
Rabi|रबी|रब्बी
Summer|ग्रीष्म|उन्हाळा
January|जनवरी|जानेवारी
February|फरवरी|फेब्रुवारी
March|मार्च|मार्च
April|अप्रैल|एप्रिल
May|मई|मे
June|जून|जून
July|जुलाई|जुलै
August|अगस्त|ऑगस्ट
September|सितंबर|सप्टेंबर
October|अक्टूबर|ऑक्टोबर
November|नवंबर|नोव्हेंबर
December|दिसंबर|डिसेंबर
Jan|जनवरी|जानेवारी
Feb|फरवरी|फेब्रुवारी
Mar|मार्च|मार्च
Apr|अप्रैल|एप्रिल
Jun|जून|जून
Jul|जुलाई|जुलै
Aug|अगस्त|ऑगस्ट
Sep|सितंबर|सप्टेंबर
Oct|अक्टूबर|ऑक्टोबर
Nov|नवंबर|नोव्हेंबर
Dec|दिसंबर|डिसेंबर
Year|वर्ष|वर्ष
YEAR|वर्ष|वर्ष
All years|सभी वर्ष|सर्व वर्षे
Status|स्थिति|स्थिती
STATUS|स्थिति|स्थिती
All statuses|सभी स्थितियाँ|सर्व स्थिती
All status|सभी स्थितियाँ|सर्व स्थिती
Pending|लंबित|प्रलंबित
Approved|स्वीकृत|मंजूर
Rejected|अस्वीकृत|नामंजूर
Draft|मसौदा|मसुदा
Schedule Generated|योजना तैयार|वेळापत्रक तयार
Confirmed|पुष्टि की गई|पुष्टी केले
Closed|बंद|बंद
Cancelled|रद्द|रद्द
Request|अनुरोध|विनंती
REQUEST|अनुरोध|विनंती
WUA|WUA|WUA
All WUAs|सभी WUA|सर्व WUA
Code|कोड|कोड
Crop|फसल|पीक
CROP|फसल|पीक
Crop / Crop Category|फसल / फसल श्रेणी|पीक / पीक वर्ग
All crops|सभी फसलें|सर्व पिके
Select crop|फसल चुनें|पीक निवडा
Banana|केला|केळी
Bajra|बाजरा|बाजरी
Chickpea|चना|हरभरा
Cotton|कपास|कापूस
Groundnut|मूंगफली|भुईमूग
Jowar|ज्वार|ज्वारी
Maize|मक्का|मका
Onion|प्याज|कांदा
Paddy|धान|भात
Pigeon pea|अरहर|तूर
Potato|आलू|बटाटा
Safflower|कुसुम|करडई
Sesame|तिल|तीळ
Soybean|सोयाबीन|सोयाबीन
Sugarcane|गन्ना|ऊस
Sunflower|सूरजमुखी|सूर्यफूल
Vegetables|सब्ज़ियाँ|भाज्या
Wheat|गेहूँ|गहू
Search|खोजें|शोधा
Search records|रिकॉर्ड खोजें|नोंदी शोधा
Search request no. or WUA|अनुरोध संख्या या WUA खोजें|विनंती क्रमांक किंवा WUA शोधा
Search cycle or ID|चक्र या ID खोजें|चक्र किंवा ID शोधा
Search WUA or code|WUA या कोड खोजें|WUA किंवा कोड शोधा
Search WUA name or code|WUA का नाम या कोड खोजें|WUA चे नाव किंवा कोड शोधा
Rows per page|प्रति पृष्ठ पंक्तियाँ|प्रति पान ओळी
per page|प्रति पृष्ठ|प्रति पान
Page|पृष्ठ|पान
No matching records|कोई मेल खाती प्रविष्टि नहीं|जुळणाऱ्या नोंदी नाहीत
No active entitlement for the selected season and year.|चुने गए मौसम और वर्ष के लिए कोई सक्रिय जल आवंटन नहीं है।|निवडलेल्या हंगाम आणि वर्षासाठी सक्रिय पाणी हक्क नाही.
Choose a season|मौसम चुनें|हंगाम निवडा
  `;
  builtIn.trim().split(String.fromCharCode(10)).forEach(line => {
    const [key, hindi, marathi] = line.trim().split('|');
    if (key && hindi && marathi) {
      translations.hi.set(key, hindi);
      translations.mr.set(key, marathi);
    }
  });
  const extraBuiltIn = {
    'Built under MRSAC faculty guidance': ['\u090f\u092e\u0906\u0930\u090f\u0938\u090f\u0938\u0940 \u0938\u0902\u0915\u093e\u092f \u0915\u0947 \u092e\u093e\u0930\u094d\u0917\u0926\u0930\u094d\u0936\u0928 \u092e\u0947\u0902 \u0928\u093f\u0930\u094d\u092e\u093f\u0924', '\u090f\u092e\u0906\u0930\u090f\u0938\u090f\u0938\u0940 \u091a\u094d\u092f\u093e \u092a\u094d\u0930\u093e\u0927\u094d\u092f\u093e\u092a\u0915\u093e\u0902\u091a\u094d\u092f\u093e \u092e\u093e\u0930\u094d\u0917\u0926\u0930\u094d\u0936\u0928\u093e\u0916\u093e\u0932\u0940 \u0928\u093f\u0930\u094d\u092e\u093f\u0924'],
    'Reservoir': ['\u091c\u0932\u093e\u0936\u092f', '\u091c\u0932\u093e\u0936\u092f'],
    'Latest readings': ['\u0928\u0935\u0940\u0928\u0924\u092e \u092a\u093e\u0920', '\u0924\u093e\u091c\u094d\u092f\u093e \u0928\u094b\u0902\u0926\u0940'],
    'Latest reading': ['\u0928\u0935\u0940\u0928\u0924\u092e \u092a\u093e\u0920', '\u0924\u093e\u091c\u0940 \u0928\u094b\u0902\u0926'],
    'Recent readings': ['\u0939\u093e\u0932\u093f\u092f\u093e \u092a\u093e\u0920', '\u0905\u0932\u0940\u0915\u0921\u0940\u0932 \u0928\u094b\u0902\u0926\u0940'],
    'readings': ['\u092a\u093e\u0920', '\u0928\u094b\u0902\u0926\u0940'],
    'Live storage %': ['\u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930 %', '\u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e %'],
    'Reservoir level (m)': ['\u091c\u0932\u093e\u0936\u092f \u0915\u093e \u0938\u094d\u0924\u0930 (m)', '\u091c\u0932\u093e\u0936\u092f\u093e\u091a\u0940 \u092a\u093e\u0924\u0933\u0940 (m)'],
    'Live %': ['\u0909\u092a\u092f\u094b\u0917\u0940 %', '\u0909\u092a\u092f\u0941\u0915\u094d\u0924 %'],
    'Prev. year live (MCM)': ['\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937 \u0915\u093e \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930 (MCM)', '\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e (MCM)'],
    'Prev. year %': ['\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937 \u0915\u093e %', '\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937\u093e\u091a\u0947 %'],
    'This year': ['\u0907\u0938 \u0935\u0930\u094d\u0937', '\u092f\u093e \u0935\u0930\u094d\u0937\u0940'],
    'Previous year': ['\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937', '\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937'],
    'Last year': ['\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937', '\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937'],
    'points': ['\u092a\u094d\u0930\u0924\u093f\u0936\u0924 \u0905\u0902\u0915', '\u091f\u0915\u094d\u0915\u0947 \u092c\u093f\u0902\u0926\u0942'],
    'Hide readings': ['\u092a\u093e\u0920 \u091b\u093f\u092a\u093e\u090f\u0901', '\u0928\u094b\u0902\u0926\u0940 \u0932\u092a\u0935\u093e'],
    'Show readings': ['\u092a\u093e\u0920 \u0926\u093f\u0916\u093e\u090f\u0901', '\u0928\u094b\u0902\u0926\u0940 \u0926\u093e\u0916\u0935\u093e'],
    'Release cycle animation': ['\u091c\u0932 \u0935\u093f\u092e\u094b\u091a\u0928 \u091a\u0915\u094d\u0930 \u090f\u0928\u093f\u092e\u0947\u0936\u0928', '\u092a\u093e\u0923\u094d\u092f\u093e\u091a\u094d\u092f\u093e \u0938\u094b\u0921\u0935\u0923\u0940 \u091a\u0915\u094d\u0930\u093e\u091a\u0947 \u090f\u0928\u093f\u092e\u0947\u0936\u0928'],
    'Select a WUA': ['\u090f\u0915 WUA \u091a\u0941\u0928\u0947\u0902', '\u090f\u0915 WUA \u0928\u093f\u0935\u0921\u093e'],
    'None': ['\u0915\u094b\u0908 \u0928\u0939\u0940\u0902', '\u0915\u094b\u0923\u0924\u0947\u0939\u0940 \u0928\u093e\u0939\u0940'],
    'Choose a cycle': ['\u090f\u0915 \u091a\u0915\u094d\u0930 \u091a\u0941\u0928\u0947\u0902', '\u090f\u0915 \u091a\u0915\u094d\u0930 \u0928\u093f\u0935\u0921\u093e'],
    'Loading...': ['\u0932\u094b\u0921 \u0939\u094b \u0930\u0939\u093e \u0939\u0948...', '\u0932\u094b\u0921 \u0939\u094b\u0924 \u0906\u0939\u0947...'],
    'In this cycle': ['\u0907\u0938 \u091a\u0915\u094d\u0930 \u092e\u0947\u0902', '\u092f\u093e \u091a\u0915\u094d\u0930\u093e\u0924'],
    'Remaining requirement, not scheduled': ['\u0936\u0947\u0937 \u0906\u0935\u0936\u094d\u092f\u0915\u0924\u093e, \u0938\u0942\u091a\u0940\u092c\u0926\u094d\u0927 \u0928\u0939\u0940\u0902', '\u0909\u0930\u0932\u0947\u0932\u0940 \u0917\u0930\u091c, \u0935\u0947\u0933\u093e\u092a\u0924\u094d\u0930\u0915\u093e\u0924 \u0928\u093e\u0939\u0940'],
    'Fulfilled': ['\u092a\u0942\u0930\u094d\u0923', '\u092a\u0942\u0930\u094d\u0923'],
    'No approved quantity': ['\u0915\u094b\u0908 \u0938\u094d\u0935\u0940\u0915\u0943\u0924 \u092e\u093e\u0924\u094d\u0930\u093e \u0928\u0939\u0940\u0902', '\u092e\u0902\u091c\u0942\u0930 \u092e\u093e\u0924\u094d\u0930\u093e \u0928\u093e\u0939\u0940'],
    'WUA colours (this cycle)': ['\u0907\u0938 \u091a\u0915\u094d\u0930 \u092e\u0947\u0902 WUA \u0915\u0947 \u0930\u0902\u0917', '\u092f\u093e \u091a\u0915\u094d\u0930\u093e\u0924 WUA \u091a\u0947 \u0930\u0902\u0917'],
    'Paths': ['\u092e\u093e\u0930\u094d\u0917', '\u092e\u093e\u0930\u094d\u0917'],
    'Selected WUA boundary': ['\u091a\u092f\u0928\u093f\u0924 WUA \u0938\u0940\u092e\u093e', '\u0928\u093f\u0935\u0921\u0932\u0947\u0932\u0940 WUA \u0938\u0940\u092e\u093e'],
    'Canal path from the dam to the WUA': ['\u092c\u093e\u0902\u0927 \u0938\u0947 WUA \u0924\u0915 \u0928\u0939\u0930 \u092e\u093e\u0930\u094d\u0917', '\u0927\u0930\u0923\u093e\u092a\u093e\u0938\u0942\u0928 WUA \u092a\u0930\u094d\u092f\u0902\u0924 \u0915\u093e\u0932\u0935\u093e \u092e\u093e\u0930\u094d\u0917'],
    'Canals inside the selected WUA': ['\u091a\u092f\u0928\u093f\u0924 WUA \u0915\u0947 \u0905\u0902\u0926\u0930 \u0915\u0940 \u0928\u0939\u0930\u0947\u0902', '\u0928\u093f\u0935\u0921\u0932\u0947\u0932\u094d\u092f\u093e WUA \u092e\u0927\u0940\u0932 \u0915\u093e\u0932\u0935\u0947'],
    'Selected WUA records': ['\u091a\u092f\u0928\u093f\u0924 WUA \u0915\u0947 \u0930\u093f\u0915\u0949\u0930\u094d\u0921', '\u0928\u093f\u0935\u0921\u0932\u0947\u0932\u094d\u092f\u093e WUA \u091a\u094d\u092f\u093e \u0928\u094b\u0902\u0926\u0940'],
    'Explore': ['\u0916\u094b\u091c\u0947\u0902', '\u0936\u094b\u0927\u093e'],
    'Interactive irrigation map': ['\u0907\u0902\u091f\u0930\u0948\u0915\u094d\u091f\u093f\u0935 \u0938\u093f\u0902\u091a\u093e\u0908 \u092e\u093e\u0928\u091a\u093f\u0924\u094d\u0930', '\u0906\u0902\u0924\u0930\u0915\u094d\u0930\u093f\u092f\u093e\u0924\u094d\u092e\u0915 \u0938\u093f\u0902\u091a\u0928 \u0928\u0915\u093e\u0936\u093e'],
    'Allocate': ['\u0906\u0935\u0902\u091f\u093f\u0924 \u0915\u0930\u0947\u0902', '\u0935\u093e\u091f\u092a \u0915\u0930\u093e'],
    'WRD allocation and history': ['WRD \u0906\u0935\u0902\u091f\u0928 \u0914\u0930 \u0907\u0924\u093f\u0939\u093e\u0938', 'WRD \u0935\u093e\u091f\u092a \u0906\u0923\u093f \u0907\u0924\u093f\u0939\u093e\u0938'],
    'WUA water-demand requests': ['WUA \u091c\u0932 \u092e\u093e\u0902\u0917 \u0906\u0935\u0947\u0926\u0928', 'WUA \u092a\u093e\u0923\u0940 \u092e\u093e\u0917\u0923\u0940 \u0935\u093f\u0928\u0902\u0924\u094d\u092f\u093e'],
    'Water availability / water demand / release scheduling': ['\u091c\u0932 \u0909\u092a\u0932\u092c\u094d\u0927\u0924\u093e / \u091c\u0932 \u092e\u093e\u0902\u0917 / \u091c\u0932 \u0935\u093f\u0924\u0930\u0923 \u0938\u092e\u092f\u0938\u093e\u0930\u0923\u0940', '\u092a\u093e\u0923\u094d\u092f\u093e\u091a\u0940 \u0909\u092a\u0932\u092c\u094d\u0927\u0924\u093e / \u092a\u093e\u0923\u094d\u092f\u093e\u091a\u0940 \u092e\u093e\u0917\u0923\u0940 / \u0938\u094b\u0921\u0935\u0923\u0940\u091a\u0947 \u0935\u0947\u0933\u093e\u092a\u0924\u094d\u0930\u0915'],
    'Gosikhurd National Project': ['\u0917\u094b\u0938\u0940\u0916\u0941\u0930\u094d\u0926 \u0930\u093e\u0937\u094d\u091f\u094d\u0930\u0940\u092f \u092a\u0930\u093f\u092f\u094b\u091c\u0928\u093e', '\u0917\u094b\u0938\u0940\u0916\u0941\u0930\u094d\u0926 \u0930\u093e\u0937\u094d\u091f\u094d\u0930\u0940\u092f \u092a\u094d\u0930\u0915\u0932\u094d\u092a'],
    'Season': ['\u092e\u094c\u0938\u092e', '\u0939\u0902\u0917\u093e\u092e'],
    'Hourly by date': ['\u0918\u0902\u091f\u0947\u0935\u093e\u0930 \u0924\u093e\u0930\u0940\u0916 \u0938\u0947', '\u0924\u093e\u0938\u093e\u0928\u0941\u0938\u093e\u0930 \u0924\u093e\u0930\u0916\u0947\u0928\u0941\u0938\u093e\u0930'],
    'Daily by month': ['\u092e\u093e\u0938\u093f\u0915 \u0926\u093f\u0928\u0935\u093e\u0930', '\u092e\u093e\u0938\u093e\u0928\u0941\u0938\u093e\u0930 \u0926\u093f\u0935\u0938\u093e\u0928\u0941\u0938\u093e\u0930'],
    'Monthly by year': ['\u0935\u0930\u094d\u0937\u093e\u0928\u0941\u0938\u093e\u0930 \u092e\u093e\u0938\u093f\u0915', '\u0935\u0930\u094d\u0937\u093e\u0928\u0941\u0938\u093e\u0930 \u092e\u093e\u0938\u093f\u0915'],
    'Annual readings': ['\u0935\u093e\u0930\u094d\u0937\u093f\u0915 \u0935\u093e\u091a\u0928', '\u0935\u093e\u0930\u094d\u0937\u093f\u0915 \u0935\u093e\u091a\u0928'],
    'A break in the line means no reading was stored for that time.': ['\u0930\u0947\u0937\u093e \u092e\u0947\u0902 \u0905\u0902\u0924\u0930 \u0915\u093e \u0905\u0930\u094d\u0925 \u0939\u0948 \u0915\u093f \u0909\u0938 \u0938\u092e\u092f \u0915\u094b\u0908 \u0930\u0940\u0921\u093f\u0902\u0917 \u0938\u0902\u0917\u094d\u0930\u0939\u093f\u0924 \u0928\u0939\u0940\u0902 \u0939\u0941\u0908', '\u0930\u0947\u0937\u0947\u0924\u0940\u0932 \u0916\u0902\u0921 \u092e\u094d\u0939\u0923\u091c\u0947 \u0924\u094d\u092f\u093e \u0935\u0947\u0933\u0940 \u0915\u094b\u0923\u0924\u0940\u0939\u0940 \u0928\u094b\u0902\u0926 \u0938\u093e\u0920\u0935\u0932\u0940 \u0917\u0947\u0932\u0940 \u0928\u093e\u0939\u0940'],
    'No active entitlement for the selected season and year.': ['\u091a\u092f\u0928\u093f\u0924 \u092e\u094c\u0938\u092e \u0914\u0930 \u0935\u0930\u094d\u0937 \u0915\u0947 \u0932\u093f\u090f \u0915\u094b\u0908 \u0938\u0915\u094d\u0930\u093f\u092f \u092a\u093e\u0928\u0940 \u0939\u0915 \u0928\u0939\u0940\u0902 \u0939\u0948', '\u0928\u093f\u0935\u0921\u0932\u0947\u0932\u094d\u092f\u093e \u0939\u0902\u0917\u093e\u092e\u093e\u0938\u093e\u0920\u0940 \u0906\u0923\u093f \u0935\u0930\u094d\u0937\u093e\u0938\u093e\u0920\u0940 \u0938\u0915\u094d\u0930\u093f\u092f \u092a\u093e\u0923\u0940 \u0939\u0915\u094d\u0915 \u0928\u093e\u0939\u0940'],
    'All roles': ['\u0938\u092d\u0940 \u092d\u0942\u092e\u093f\u0915\u093e\u090f\u0901', '\u0938\u0930\u094d\u0935 \u092d\u0942\u092e\u093f\u0915\u093e'],
    'All status': ['\u0938\u092d\u0940 \u0938\u094d\u0925\u093f\u0924\u093f\u092f\u093e\u0901', '\u0938\u0930\u094d\u0935 \u0938\u094d\u0925\u093f\u0924\u0940'],
    'Inactive / previous': ['\u0928\u093f\u0937\u094d\u0915\u094d\u0930\u093f\u092f / \u092a\u093f\u091b\u0932\u093e', '\u0928\u093f\u0937\u094d\u0915\u094d\u0930\u093f\u092f / \u092e\u093e\u0917\u0940\u0932'],
    'Actions': ['\u0915\u093e\u0930\u094d\u092f\u0935\u093e\u0939\u093f\u092f\u093e\u0901', '\u0915\u0943\u0924\u0940'],
    'Export': ['\u0928\u093f\u0930\u094d\u092f\u093e\u0924', '\u0928\u093f\u0930\u094d\u092f\u093e\u0924'],
    'Live (MCM)': ['\u0938\u091c\u0940\u0935 (MCM)', '\u091c\u093f\u0935\u0902\u0924 (MCM)'],
    'Gross (MCM)': ['\u0915\u0941\u0932 (MCM)', '\u090f\u0915\u0942\u0923 (MCM)'],
    'Dam ID': ['\u092c\u093e\u0902\u0927 ID', '\u0927\u0930\u0923 ID'],
    'Date / time': ['\u0924\u093e\u0930\u0940\u0916 / \u0938\u092e\u092f', '\u0926\u093f\u0928\u093e\u0902\u0915 / \u0935\u0947\u0933'],
    'Level (m)': ['\u0938\u094d\u0924\u0930 (m)', '\u092a\u093e\u0924\u0933\u0940 (m)'],
    'Live storage (MCM)': ['\u0909\u092a\u092f\u094b\u0917\u0940 \u0938\u093e\u0920\u093e (MCM)', '\u0909\u092a\u092f\u094b\u0917\u0940 \u0938\u093e\u0920\u093e (MCM)'],
    'Gross storage (MCM)': ['\u0915\u0941\u0932 \u0938\u093e\u0920\u093e (MCM)', '\u090f\u0915\u0942\u0923 \u0938\u093e\u0920\u093e (MCM)'],
    'WUA Name': ['WUA \u0915\u093e \u0928\u093e\u092e', 'WUA \u091a\u0947 \u0928\u093e\u0935'],
    'Search': ['\u0916\u094b\u091c\u0947\u0902', '\u0936\u094b\u0927\u093e'],
    'ROLE': ['\u092d\u0942\u092e\u093f\u0915\u093e', '\u092d\u0942\u092e\u093f\u0915\u093e'],
    'ACTIONS': ['\u0915\u093e\u0930\u094d\u092f\u0935\u093e\u0939\u093f\u092f\u093e\u0901', '\u0915\u0943\u0924\u0940'],
    'All weeks': ['\u0938\u092d\u0940 \u0938\u092a\u094d\u0924\u093e\u0939', '\u0938\u0930\u094d\u0935 \u0906\u0920\u0935\u0921\u0947'],
    'Released (MCM)': ['\u091c\u093e\u0930\u0940 \u0915\u093f\u092f\u093e (MCM)', '\u0938\u094b\u0921\u0932\u0947 (MCM)'],
    'Not covered by plan': ['\u092f\u094b\u091c\u0928\u093e \u092e\u0947\u0902 \u0936\u093e\u092e\u093f\u0932 \u0928\u0939\u0940\u0902', '\u092f\u094b\u091c\u0928\u0947\u0924 \u0938\u092e\u093e\u0935\u093f\u0937\u094d\u091f \u0928\u093e\u0939\u0940'],
    'WUAs fulfilled': ['\u092a\u0942\u0930\u094d\u0923 \u0939\u0941\u090f WUA', '\u092a\u0942\u0930\u094d\u0923 \u091d\u093e\u0932\u0947\u0932\u094d\u092f\u093e WUA'],
    'Layers': ['\u092a\u0930\u0924\u0947\u0902', '\u0938\u094d\u0924\u0930'],
    'Irrigation Water Management Decision Support System': ['\u0938\u093f\u0902\u091a\u093e\u0908 \u091c\u0932 \u092a\u094d\u0930\u092c\u0902\u0927\u0928 \u0928\u093f\u0930\u094d\u0923\u092f \u0938\u0939\u093e\u092f\u0915 \u092a\u094d\u0930\u0923\u093e\u0932\u0940', '\u0938\u093f\u0902\u091a\u0928 \u091c\u0932 \u0935\u094d\u092f\u0935\u0938\u094d\u0925\u093e\u092a\u0928 \u0928\u093f\u0930\u094d\u0923\u092f \u0938\u0939\u093e\u092f\u094d\u092f \u092a\u094d\u0930\u0923\u093e\u0932\u0940'],
    'No records': ['\u0915\u094b\u0908 \u0930\u093f\u0915\u0949\u0930\u094d\u0921 \u0928\u0939\u0940\u0902', '\u0915\u094b\u0923\u0924\u0940\u0939\u0940 \u0928\u094b\u0902\u0926 \u0928\u093e\u0939\u0940'],
    'Generated by SinchAI': ['SinchAI \u0926\u094d\u0935\u093e\u0930\u093e \u0924\u0948\u092f\u093e\u0930', 'SinchAI \u0926\u094d\u0935\u093e\u0930\u0947 \u0924\u092f\u093e\u0930'],
    'Water Requests Report': ['\u091c\u0932 \u0906\u0935\u0947\u0926\u0928 \u0930\u093f\u092a\u094b\u0930\u094d\u091f', '\u092a\u093e\u0923\u0940 \u0935\u093f\u0928\u0902\u0924\u094d\u092f\u093e\u0902\u091a\u093e \u0905\u0939\u0935\u093e\u0932']
    ,'Looking it up...': ['\u0916\u094b\u091c\u093e \u091c\u093e \u0930\u0939\u093e \u0939\u0948...', '\u0936\u094b\u0927\u0924 \u0906\u0939\u0947...']
    ,'Close chat': ['\u091a\u0948\u091f \u092c\u0902\u0926 \u0915\u0930\u0947\u0902', '\u091a\u0945\u091f \u092c\u0902\u0926 \u0915\u0930\u093e']
    ,'Your question': ['\u0906\u092a\u0915\u093e \u092a\u094d\u0930\u0936\u094d\u0928', '\u0924\u0941\u092e\u091a\u093e \u092a\u094d\u0930\u0936\u094d\u0928']
    ,'Type your question': ['\u0905\u092a\u0928\u093e \u092a\u094d\u0930\u0936\u094d\u0928 \u0932\u093f\u0916\u0947\u0902', '\u0924\u0941\u092e\u091a\u093e \u092a\u094d\u0930\u0936\u094d\u0928 \u0932\u093f\u0939\u093e']
    ,'Send': ['\u092d\u0947\u091c\u0947\u0902', '\u092a\u093e\u0920\u0935\u093e']
    ,'Signed in': ['\u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u093f\u092f\u093e', '\u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0947\u0932\u0947']
    ,'Administrator': ['\u092a\u094d\u0930\u0936\u093e\u0938\u0915', '\u092a\u094d\u0930\u0936\u093e\u0938\u0915']
    ,'The assistant could not read the requested records.': ['\u0938\u0939\u093e\u092f\u0915 \u092e\u093e\u0902\u0917\u0947 \u0917\u090f \u0930\u093f\u0915\u0949\u0930\u094d\u0921 \u0928\u0939\u0940\u0902 \u092a\u0922\u093c \u0938\u0915\u093e।', '\u0938\u0939\u093e\u092f\u094d\u092f\u0915\u093e\u0932\u093e \u092e\u093e\u0917\u093f\u0924\u0932\u094d\u092f\u093e \u0928\u094b\u0902\u0926\u0940 \u0935\u093e\u091a\u0924\u093e \u0906\u0932\u094d\u092f\u093e \u0928\u093e\u0939\u0940\u0924।']
    ,'The assistant could not connect. If your session expired, sign in again.': ['\u0938\u0939\u093e\u092f\u0915 \u0938\u0947 \u0915\u0928\u0947\u0915\u094d\u091f \u0928\u0939\u0940\u0902 \u0939\u094b \u0938\u0915\u093e। \u0938\u0924\u094d\u0930 \u0938\u092e\u093e\u092a\u094d\u0924 \u0939\u094b \u0917\u092f\u093e \u0939\u0948 \u0924\u094b \u092b\u093f\u0930 \u0938\u0947 \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0947\u0902।', '\u0938\u0939\u093e\u092f\u094d\u092f\u0915\u093e\u0936\u0940 \u091c\u094b\u0921\u0924\u093e \u0906\u0932\u0947 \u0928\u093e\u0939\u0940। \u0938\u0924\u094d\u0930 \u0938\u0902\u092a\u0932\u0947 \u0905\u0938\u0947\u0932 \u0924\u0930 \u092a\u0941\u0928\u094d\u0939\u093e \u092a\u094d\u0930\u0935\u0947\u0936 \u0915\u0930\u093e.']
    ,'Project assistant is temporarily unavailable. Please try again.': ['\u092a\u094d\u0930\u094b\u091c\u0947\u0915\u094d\u091f \u0938\u0939\u093e\u092f\u0915 \u0905\u092d\u0940 \u0909\u092a\u0932\u092c\u094d\u0927 \u0928\u0939\u0940\u0902 \u0939\u0948। \u0915\u0943\u092a\u092f\u093e \u092b\u093f\u0930 \u0938\u0947 \u092a\u094d\u0930\u092f\u093e\u0938 \u0915\u0930\u0947\u0902।', '\u092a\u094d\u0930\u094b\u091c\u0947\u0915\u094d\u091f \u0938\u0939\u093e\u092f\u094d\u092f\u0915 \u0938\u0927\u094d\u092f\u093e \u0909\u092a\u0932\u092c\u094d\u0927 \u0928\u093e\u0939\u0940। \u0915\u0943\u092a\u092f\u093e \u092a\u0941\u0928\u094d\u0939\u093e \u092a\u094d\u0930\u092f\u0924\u094d\u0928 \u0915\u0930\u093e.']
    ,'Ask about dam storage, a WUA, or release cycles. Type help for examples.': ['\u092c\u093e\u0902\u0927 \u0915\u0947 \u091c\u0932 \u0938\u0902\u091a\u092f, WUA \u092f\u093e \u091c\u0932 \u0935\u093f\u092e\u094b\u091a\u0928 \u091a\u0915\u094d\u0930\u094b\u0902 \u0915\u0947 \u092c\u093e\u0930\u0947 \u092e\u0947\u0902 \u092a\u0942\u091b\u0947\u0902। \u0909\u0926\u093e\u0939\u0930\u0923\u094b\u0902 \u0915\u0947 \u0932\u093f\u090f \u0938\u0939\u093e\u092f\u0924\u093e \u0932\u093f\u0916\u0947\u0902।', '\u092c\u093e\u0902\u0927\u093e\u0924\u0940\u0932 \u0938\u093e\u0920\u093e, WUA \u0915\u093f\u0902\u0935\u093e \u092a\u093e\u0923\u094d\u092f\u093e\u091a\u094d\u092f\u093e \u0938\u094b\u0921\u0935\u0923\u0940 \u091a\u0915\u094d\u0930\u093e\u0902\u092c\u0926\u094d\u0926\u0932 \u0935\u093f\u091a\u093e\u0930\u093e। \u0909\u0926\u093e\u0939\u0930\u0923\u093e\u0902\u0938\u093e\u0920\u0940 \u092e\u0926\u0924 \u0932\u093f\u0939\u093e.']
    ,'I can help you sign in. Ask about your username, password, or access.': ['\u092e\u0948\u0902 \u0906\u092a\u0915\u094b \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0928\u0947 \u092e\u0947\u0902 \u092e\u0926\u0926 \u0915\u0930 \u0938\u0915\u0924\u093e \u0939\u0942\u0901। \u0905\u092a\u0928\u0947 \u092f\u0942\u091c\u0930\u0928\u0947\u092e, \u092a\u093e\u0938\u0935\u0930\u094d\u0921 \u092f\u093e \u0905\u0915\u094d\u0938\u0947\u0938 \u0915\u0947 \u092c\u093e\u0930\u0947 \u092e\u0947\u0902 \u092a\u0942\u091b\u0947\u0902।', '\u092e\u0940 \u0924\u0941\u092e\u094d\u0939\u093e\u0932\u093e \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0923\u094d\u092f\u093e\u0924 \u092e\u0926\u0924 \u0915\u0930\u0942 \u0936\u0915\u0924\u094b। \u0924\u0941\u092e\u091a\u094d\u092f\u093e \u0935\u093e\u092a\u0930\u0915\u0930\u094d\u0924\u093e\u0928\u093e\u0935, \u092a\u093e\u0938\u0935\u0930\u094d\u0921 \u0915\u093f\u0902\u0935\u093e \u092a\u094d\u0930\u0935\u0947\u0936 \u0905\u0927\u093f\u0915\u093e\u0930\u093e\u0902\u092c\u0926\u094d\u0926\u0932 \u0935\u093f\u091a\u093e\u0930.']
    ,'Ask about the latest reservoir reading or where to find a feature.': ['\u0924\u093e\u091c\u093c\u093e \u091c\u0932\u093e\u0936\u092f \u0930\u0940\u0921\u093f\u0902\u0917 \u092f\u093e \u0915\u093f\u0938\u0940 \u0938\u0941\u0935\u093f\u0927\u093e \u0915\u094b \u0915\u0939\u093e\u0901 \u092a\u093e\u090f\u0901, \u092f\u0939 \u092a\u0942\u091b\u0947\u0902।', '\u0924\u093e\u091c\u094d\u092f\u093e \u091c\u0932\u093e\u0936\u092f \u0935\u093e\u091a\u0928\u093e\u092c\u0926\u094d\u0926\u0932 \u0915\u093f\u0902\u0935\u093e \u0915\u094b\u0923\u0924\u0947 \u0935\u0948\u0936\u093f\u0937\u094d\u091f\u094d\u092f \u0915\u0941\u0920\u0947 \u092e\u093f\u0933\u0947\u0932 \u092f\u093e\u092c\u0926\u094d\u0926\u0932 \u0935\u093f\u091a\u093e\u0930\u093e.']
  };
  Object.assign(extraBuiltIn, {
    'Filter': ['छनन', 'गाळणी'],
    'Show everything': ['सब कुछ दिखाएँ', 'सर्व दाखवा'],
    'Everything is shown.': ['सब कुछ दिखाया जा रहा है।', 'सर्व काही दाखवले आहे.'],
    'Link from the dam to the canal network': ['बाँध से नहर नेटवर्क तक का मार्ग', 'धरणापासून कालव्यांच्या जाळ्यापर्यंतचा मार्ग'],
    'Water moving along the path (animation)': ['मार्ग पर बहते पानी का एनीमेशन', 'मार्गावरून वाहणाऱ्या पाण्याचे अॅनिमेशन'],
    'Canal path followed': ['अनुसरित नहर मार्ग', 'अनुसरलेला कालवा मार्ग'],
    'Select a WUA to see the canals its water follows.': ['पानी किन नहरों से होकर जाता है, यह देखने के लिए WUA चुनें।', 'पाणी कोणत्या कालव्यांतून जाते ते पाहण्यासाठी WUA निवडा.'],
    'A verified canal path from the dam is not available for': ['बाँध से सत्यापित नहर मार्ग उपलब्ध नहीं है:', 'धरणापासून सत्यापित कालवा मार्ग उपलब्ध नाही:'],
    'CANAL PATH FOLLOWED': ['अनुसरित नहर मार्ग', 'अनुसरलेला कालवा मार्ग'],
    'A path WUA water follows to see the canals.': ['नहरों को देखने के लिए WUA तक पानी का मार्ग।', 'WUA पर्यंत पाणी कोणत्या कालव्यांतून जाते ते पहा.'],
    'The GIS service is unavailable right now (server side). Try again later.': ['GIS सेवा अभी उपलब्ध नहीं है (सर्वर की ओर से)। बाद में फिर से प्रयास करें।', 'GIS सेवा सध्या उपलब्ध नाही (सर्व्हरकडून). नंतर पुन्हा प्रयत्न करा.'],
    'Dam Bund': ['बाँध', 'धरण'],
    'Dam Location': ['बाँध का स्थान', 'धरणाचे स्थळ'],
    'Dam Wall': ['बाँध की दीवार', 'धरणाची भिंत'],
    'WUA Boundary': ['WUA सीमा', 'WUA सीमा'],
    'Village Boundary': ['गाँव की सीमा', 'गावाची सीमा'],
    'Canal Network': ['नहर नेटवर्क', 'कालवा जाळे'],
    'Zoom': ['ज़ूम करें', 'झूम करा'],
    'Water available to request': ['आवेदन के लिए उपलब्ध पानी', 'विनंतीसाठी उपलब्ध पाणी'],
    'New water request': ['पानी के लिए नया आवेदन', 'पाण्यासाठी नवीन विनंती'],
    'Supply period': ['आपूर्ति अवधि', 'पुरवठा कालावधी'],
    'Area Requested (ha) *': ['अनुरोधित क्षेत्र (ha) *', 'मागितलेले क्षेत्र (ha) *'],
    'Water Demand (MCM) *': ['जल मांग (MCM) *', 'पाण्याची मागणी (MCM) *'],
    'Season start year *': ['मौसम आरंभ वर्ष *', 'हंगाम आरंभ वर्ष *'],
    'Submit request': ['आवेदन जमा करें', 'विनंती सादर करा'],
    'Request history': ['आवेदन इतिहास', 'विनंतीचा इतिहास'],
    'My Requests': ['मेरे आवेदन', 'माझ्या विनंत्या'],
    'Entitlement records': ['जल आवंटन रिकॉर्ड', 'पाणी हक्क नोंदी'],
    'Add entitlement': ['जल आवंटन जोड़ें', 'पाणी हक्क जोडा'],
    'Record correction': ['संशोधन दर्ज करें', 'दुरुस्ती नोंदवा'],
    'History and corrections': ['इतिहास और संशोधन', 'इतिहास आणि दुरुस्त्या'],
    'WRD decision': ['WRD का निर्णय', 'WRD चा निर्णय'],
    'Partly approved': ['आंशिक रूप से स्वीकृत', 'अंशतः मंजूर'],
    'Asked (MCM)': ['मांगा (MCM)', 'मागितले (MCM)'],
    'Approved (MCM)': ['स्वीकृत (MCM)', 'मंजूर (MCM)'],
    'Requested / approved (MCM)': ['अनुरोधित / स्वीकृत (MCM)', 'मागितलेले / मंजूर (MCM)']
  });
  Object.entries(extraBuiltIn).forEach(([key, values]) => { translations.hi.set(key, values[0]); translations.mr.set(key, values[1]); });

  // Prefer the screenshot-specific local labels over the general language
  // service so dates, names, statuses, and map controls stay consistent.
  const localDictionary = window.SinchAIPortalDictionary || {};
  Object.entries(localDictionary.en || {}).forEach(([key, value]) => translations.en.set(key, value));
  Object.entries(localDictionary.hi || {}).forEach(([key, value]) => translations.hi.set(key, value));
  Object.entries(localDictionary.mr || {}).forEach(([key, value]) => translations.mr.set(key, value));

  function translatedValue(source, lang) {
    const dictionary = translations[lang];
    const trimmed = source.trim();
    if (dictionary.has(trimmed)) return dictionary.get(trimmed);
    // Composite labels below are translated from known dictionary entries.
    // Unmatched phrases stay in their original language; UI labels are never
    // sent to the language model.
    for (const [label, translated] of dictionary) {
      if (label.toLocaleLowerCase() === trimmed.toLocaleLowerCase()) return translated;
    }
    const monthAliases = { Jan: 'January', Feb: 'February', Mar: 'March', Apr: 'April', Jun: 'June', Jul: 'July', Aug: 'August', Sep: 'September', Sept: 'September', Oct: 'October', Nov: 'November', Dec: 'December' };
    const translatedMonth = value => {
      const full = monthAliases[value] || value;
      for (const [label, translated] of dictionary) {
        if (label.toLocaleLowerCase() === full.toLocaleLowerCase()) return translated;
      }
      return value;
    };
    const dictionaryLabel = value => {
      for (const [label, translated] of dictionary) {
        if (label.toLocaleLowerCase() === value.toLocaleLowerCase()) return translated;
      }
      return value;
    };
    let match = /^(January|February|March|April|May|June|July|August|September|Sept|October|November|December|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+(\d{4})$/i.exec(trimmed);
    if (match) return translatedMonth(match[1]) + ' ' + match[2];
    match = /^(\d{1,2})\s+(January|February|March|April|May|June|July|August|September|Sept|October|November|December|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Oct|Nov|Dec),?\s+(\d{4}),?$/i.exec(trimmed);
    if (match) return match[1] + ' ' + translatedMonth(match[2]) + ' ' + match[3];
    match = /^([\u00b7\u2022-]\s*)?Reservoir\s+([A-Z0-9-]+)$/i.exec(trimmed);
    if (match) return (match[1] || '') + dictionaryLabel('Reservoir') + ' ' + match[2];
    match = /^(This year|Last year)\s+(\d+(?:\.\d+)?)\s*%$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + match[2] + '%';
    match = /^(Latest\s+)?(\d+)\s+readings?$/i.exec(trimmed);
    if (match) return (match[1] ? (dictionary.get('Latest') || 'Latest') + ' ' : '') + match[2] + ' ' + (dictionary.get('readings') || 'readings');
    match = /^(Kharif|Rabi|Summer)\s+(\d{4})\s+demand:?$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + match[2] + ' ' + dictionaryLabel('Demand') + (/:$/.test(trimmed) ? ':' : '');
    match = /^(Kharif|Rabi|Summer)\s+(\d{4})$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + match[2];
    match = /^(Kharif|Rabi|Summer)\s+(\d{4})\s*[\u00b7\u2022]\s*Cycle\s+(\d+)$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + match[2] + ' ' + String.fromCharCode(183) + ' ' + dictionaryLabel('Cycle') + ' ' + match[3];
    match = /^(Water Entitlement|My Weekly Schedule)\s*[\u00b7\u2022]\s*(.+)$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + String.fromCharCode(183) + ' ' + dictionaryLabel(match[2]);
    match = /^Latest balance\s*[\u00b7:]\s*(Kharif|Rabi|Summer)\s+(\d{4})$/i.exec(trimmed);
    if (match) return dictionaryLabel('Latest balance') + ' ' + String.fromCharCode(183) + ' ' + dictionaryLabel(match[1]) + ' ' + match[2];
    match = /^(Released|Unmet)\s+([\d,.]+)\s*MCM$/i.exec(trimmed);
    if (match) return dictionaryLabel(match[1]) + ' ' + match[2] + ' MCM';
    match = /^Entitlement\s+([\d,.]+)\s*MCM\s*[\u00b7\u2022]\s*Requested or approved\s+([\d,.]+)\s*MCM\s*[\u00b7\u2022]\s*Available to request\s+([\d,.]+)\s*MCM$/i.exec(trimmed);
    if (match) return dictionaryLabel('Entitlement') + ' ' + match[1] + ' MCM ' + String.fromCharCode(183) + ' ' +
      dictionaryLabel('Requested or approved') + ' ' + match[2] + ' MCM ' + String.fromCharCode(183) + ' ' +
      dictionaryLabel('Available to request') + ' ' + match[3] + ' MCM';
    match = /^(\d{1,2}):(\d{2})\s*(am|pm)$/i.exec(trimmed);
    if (match) {
      const hour = Number(match[1]);
      const period = match[3].toLowerCase();
      const localizedPeriod = lang === 'hi'
        ? (period === 'am' ? (hour === 12 ? '\u092e\u0927\u094d\u092f\u0930\u093e\u0924\u094d\u0930\u093f' : '\u092a\u0942\u0930\u094d\u0935\u093e\u0939\u094d\u0928') : (hour === 12 ? '\u0926\u094b\u092a\u0939\u0930' : '\u0905\u092a\u0930\u093e\u0939\u094d\u0928'))
        : (period === 'am' ? (hour === 12 ? '\u092e\u0927\u094d\u092f\u0930\u093e\u0924\u094d\u0930\u0940' : '\u0938\u0915\u093e\u0933\u0940') : '\u0926\u0941\u092a\u093e\u0930\u0940');
      return match[1] + ':' + match[2] + ' ' + localizedPeriod;
    }
    match = /^(\d{1,2})\s+(January|February|March|April|May|June|July|August|September|Sept|October|November|December|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+(\d{4}),?\s+(\d{1,2}):(\d{2})\s*(am|pm)$/i.exec(trimmed);
    if (match) {
      const hour = Number(match[4]);
      const period = match[6].toLowerCase();
      const localizedPeriod = lang === 'hi'
        ? (period === 'am' ? (hour === 12 ? '\u092e\u0927\u094d\u092f\u0930\u093e\u0924\u094d\u0930\u093f' : '\u092a\u0942\u0930\u094d\u0935\u093e\u0939\u094d\u0928') : (hour === 12 ? '\u0926\u094b\u092a\u0939\u0930' : '\u0905\u092a\u0930\u093e\u0939\u094d\u0928'))
        : (period === 'am' ? (hour === 12 ? '\u092e\u0927\u094d\u092f\u0930\u093e\u0924\u094d\u0930\u0940' : '\u0938\u0915\u093e\u0933\u0940') : '\u0926\u0941\u092a\u093e\u0930\u0940');
      return match[1] + ' ' + translatedMonth(match[2]) + ' ' + match[3] + ', ' + match[4] + ':' + match[5] + ' ' + localizedPeriod;
    }
    match = /^(\d{1,2}\s+[A-Za-z]{3,9}\s+\d{4})\s+to\s+(\d{1,2}\s+[A-Za-z]{3,9}\s+\d{4})(?:\s*[\u00b7\u2022]\s*Seasonal plan,?\s*week\s+(\d+)\s+of\s+(\d+))?$/i.exec(trimmed);
    if (match) {
      const start = translatedValue(match[1], lang) || match[1];
      const end = translatedValue(match[2], lang) || match[2];
      const between = lang === 'hi' ? '\u0938\u0947' : '\u0924\u0947';
      if (!match[3]) return start + between + end;
      return start + between + end + ' ' + String.fromCharCode(183) + ' ' + dictionaryLabel('Seasonal plan') + ', ' +
        dictionaryLabel('Week') + ' ' + match[3] + '/' + match[4];
    }
    match = /^(Cycle|Week)\s+(\d+)$/i.exec(trimmed);
    if (match) return (dictionary.get(match[1]) || match[1]) + ' ' + match[2];
    return null;
  }
  let scheduled = false;
  let transitionId = 0;
  let transitioning = false;
  let transitioningTo = 'en';

  function showTransition(lang) {
    transitioning = true;
    transitioningTo = lang;
    transitionId++;
    document.documentElement.setAttribute('aria-busy', 'true');
    return transitionId;
  }

  function finishTransition(id) {
    if (!transitioning || id !== transitionId) return;
    transitioning = false;
    document.documentElement.removeAttribute('aria-busy');
  }

  function ensureStableOptionValues() {
    document.querySelectorAll('option:not([value])').forEach(option => {
      // Implicit option values otherwise become the translated visible label.
      option.setAttribute('value', option.value);
    });
  }

  function language() {
    try {
      const selected = localStorage.getItem(LANGUAGE_KEY);
      return selected === 'hi' || selected === 'mr' ? selected : 'en';
    } catch (_) { return 'en'; }
  }

  async function model(mode, lang, strings, sourceLang) {
    const body = new URLSearchParams({ mode, lang });
    if (sourceLang) body.set('source', sourceLang);
    strings.forEach(value => body.append('text', value));
    const response = await fetch(serviceUrl, {
      method: 'POST',
      headers: { 'X-Portal': 'SinchAI' },
      body
    });
    if (!response.ok) throw new Error('Language service unavailable');
    const payload = await response.json();
    if (typeof payload.response !== 'string') throw new Error('Invalid language response');
    return JSON.parse(payload.response);
  }

  window.sinchaiLanguage = { language, model, translateText: (text, lang = language()) => lang === 'en' ? String(text) : (translatedValue(String(text), lang) || String(text)) };

  function sourceForText(node) {
    const state = textState.get(node);
    if (state && (node.data === state.applied || node.data === state.source)) return state.source;
    const source = node.data;
    textState.set(node, { source, sourceLang: sourceLanguage(source), applied: source });
    return source;
  }

  function hasDevanagari(value) { return /[\u0900-\u097f]/.test(value); }
  function sourceLanguage(value) {
    if (!hasDevanagari(value)) return 'en';
    // Marathi-only letters/marks let us identify many pre-localized strings
    // regardless of the language currently selected in localStorage.
    if (/[\u0931\u0933\u0945\u0949]/.test(value)) return 'mr';
    const selected = language();
    // When Marathi is selected on first load, Hindi source text must still be
    // detected and converted; do not assume its source language from the target.
    if (selected === 'mr') return 'auto';
    return selected === 'hi' ? 'hi' : 'auto';
  }

  function sourceForAttribute(element, name) {
    let state = attributeState.get(element);
    if (!state) { state = new Map(); attributeState.set(element, state); }
    const current = element.getAttribute(name) || '';
    const prior = state.get(name);
    if (prior && (current === prior.applied || current === prior.source)) return prior.source;
    state.set(name, { source: current, sourceLang: sourceLanguage(current), applied: current });
    return current;
  }

  function replaceText(node, source, lang) {
    const trimmed = source.trim();
    if (!trimmed || (!/[A-Za-z]/.test(trimmed) && !hasDevanagari(trimmed))) return;
    const state = textState.get(node);
    const translated = translations[lang].get(trimmed) ||
      (state.sourceLang === 'en' ? translatedValue(trimmed, lang) : null);
    if (!translated) return;
    const leading = source.match(/^\s*/)?.[0] || '';
    const trailing = source.match(/\s*$/)?.[0] || '';
    const output = leading + translated + trailing;
    state.applied = output;
    if (node.data !== output) node.data = output;
  }

  function replaceAttribute(element, name, source, lang) {
    const trimmed = source.trim();
    if (!trimmed || (!/[A-Za-z]/.test(trimmed) && !hasDevanagari(trimmed))) return;
    const state = attributeState.get(element).get(name);
    const translated = translations[lang].get(trimmed) ||
      (state.sourceLang === 'en' ? translatedValue(trimmed, lang) : null);
    if (!translated) return;
    const output = source.replace(trimmed, translated);
    state.applied = output;
    if (element.getAttribute(name) !== output) element.setAttribute(name, output);
  }

  function shouldIgnore(node) {
    const parent = node.parentElement;
    if (!parent) return true;
    if (parent.closest('script,style,textarea,[contenteditable],.code,.portal-language,#portal-language-status')) return true;
    const log = parent.closest('.portal-chat-log');
    // Translate the assistant's opening help text with the interface. Keep user
    // prompts and answers in the language used for that conversation.
    if (log && !parent.closest('.portal-chat-intro')) return true;
    return false;
  }

  function collect(lang) {
    const missing = { english: new Set(), native: new Map() };
    const walker = document.createTreeWalker(document.documentElement, NodeFilter.SHOW_TEXT);
    let node;
    while ((node = walker.nextNode())) {
      if (shouldIgnore(node)) continue;
      const source = sourceForText(node);
      const state = textState.get(node);
      const key = source.trim();
      if (!key || (!/[A-Za-z]/.test(key) && !hasDevanagari(key))) continue;
      if (state.sourceLang === lang || (state.sourceLang === 'en' && lang === 'en')) {
        state.applied = source;
        if (node.data !== source) node.data = source;
        continue;
      }
      if (translations[lang].has(key) || (state.sourceLang === 'en' && translatedValue(key, lang))) replaceText(node, source, lang);
      else if (state.sourceLang === 'en') missing.english.add(key);
      else missing.native.set(key, state.sourceLang);
    }

    const attributes = '[placeholder],[title],[aria-label],[aria-description],[alt],button[value],input[type="button"][value],input[type="submit"][value]';
    document.querySelectorAll(attributes).forEach(element => {
      if (element.closest('script,style,.portal-language')) return;
      ['placeholder', 'title', 'aria-label', 'aria-description', 'alt', 'value'].forEach(name => {
        if (!element.hasAttribute(name)) return;
        const source = sourceForAttribute(element, name);
        const state = attributeState.get(element).get(name);
        const key = source.trim();
        if (!key || (!/[A-Za-z]/.test(key) && !hasDevanagari(key))) return;
        if (state.sourceLang === lang || (state.sourceLang === 'en' && lang === 'en')) {
          state.applied = source;
          if (element.getAttribute(name) !== source) element.setAttribute(name, source);
          return;
        }
        if (translations[lang].has(key) || (state.sourceLang === 'en' && translatedValue(key, lang))) replaceAttribute(element, name, source, lang);
        else if (state.sourceLang === 'en') missing.english.add(key);
        else missing.native.set(key, state.sourceLang);
      });
    });

    return {
      english: [...missing.english],
      native: [...missing.native.entries()]
    };
  }

  function update() {
    scheduled = false;
    const lang = language();
    ensureStableOptionValues();
    document.documentElement.lang = lang;
    const languageNames = {
      en: { menu: 'Select language', en: 'English', hi: 'Hindi', mr: 'Marathi' },
      hi: { menu: '\u092d\u093e\u0937\u093e \u091a\u0941\u0928\u0947\u0902', en: '\u0905\u0902\u0917\u094d\u0930\u0947\u091c\u093c\u0940', hi: '\u0939\u093f\u0928\u094d\u0926\u0940', mr: '\u092e\u0930\u093e\u0920\u0940' },
      mr: { menu: '\u092d\u093e\u0937\u093e \u0928\u093f\u0935\u0921\u093e', en: '\u0907\u0902\u0917\u094d\u0930\u091c\u0940', hi: '\u0939\u093f\u0902\u0926\u0940', mr: '\u092e\u0930\u093e\u0920\u0940' }
    };
    const picker = document.querySelector('.portal-language');
    if (picker) {
      const names = languageNames[lang] || languageNames.en;
      picker.setAttribute('aria-label', names.menu);
      picker.querySelectorAll('button').forEach(button => { button.textContent = names[button.lang] || button.lang; });
    }
    document.querySelectorAll('.portal-language button').forEach(button => {
      button.setAttribute('aria-pressed', String(button.lang === lang));
    });
    collect(lang);
    if (transitioning && transitioningTo === lang) {
      finishTransition(transitionId);
    }
  }

  function schedule() {
    if (scheduled) return;
    scheduled = true;
    setTimeout(update, 80);
  }

  function addLanguagePicker() {
    if (document.querySelector('.portal-language')) return;
    const group = document.createElement('nav');
    group.className = 'portal-language';
    group.setAttribute('aria-label', 'Select language');
    for (const [code, caption] of [['en', 'English'], ['hi', '\u0939\u093f\u0928\u094d\u0926\u0940'], ['mr', '\u092e\u0930\u093e\u0920\u0940']]) {
      const button = document.createElement('button');
      button.type = 'button';
      button.lang = code;
      button.textContent = caption;
      group.append(button);
    }
    (document.querySelector('.site-header .header-actions, .header-actions') || document.body).prepend(group);
  }

  document.addEventListener('DOMContentLoaded', () => {
    addLanguagePicker();
    if (language() !== 'en') showTransition(language());
    document.addEventListener('click', event => {
      const button = event.target.closest('.portal-language button');
      if (!button) return;
      try { localStorage.setItem(LANGUAGE_KEY, button.lang); } catch (_) { }
      showTransition(button.lang);
      schedule();
    });
    window.addEventListener('storage', schedule);
    new MutationObserver(schedule).observe(document.documentElement, { subtree: true, childList: true, characterData: true });
    schedule();
  });
})();
