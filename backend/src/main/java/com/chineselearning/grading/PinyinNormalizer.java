package com.chineselearning.grading;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

final class PinyinNormalizer {
    private static final Pattern SEPARATOR = Pattern.compile("(?U)\\s*['’]\\s*|\\s+");
    private static final String TONE_MARKS = "\u0304\u0301\u030C\u0300";
    private static final int MAX_SYLLABLE_LENGTH = 8;

    // Written syllables in standard Mandarin, without tone marks.
    private static final Set<String> SYLLABLES = Set.of("""
        a ai an ang ao e ê ei en eng er o ou m n ng hm hng
        ba bai ban bang bao bei ben beng bi bian biao bie bin bing bo bu
        pa pai pan pang pao pei pen peng pi pian piao pie pin ping po pou pu
        ma mai man mang mao me mei men meng mi mian miao mie min ming miu mo mou mu
        fa fan fang fei fen feng fo fou fu
        da dai dan dang dao de dei den deng di dia dian diao die ding diu dong dou du duan dui dun duo
        ta tai tan tang tao te teng ti tian tiao tie ting tong tou tu tuan tui tun tuo
        na nai nan nang nao ne nei nen neng ni nian niang niao nie nin ning niu nong nou nu nuan nuo nü nüe
        la lai lan lang lao le lei leng li lia lian liang liao lie lin ling liu lo long lou lu luan lun luo lü lüe
        ga gai gan gang gao ge gei gen geng gong gou gu gua guai guan guang gui gun guo
        ka kai kan kang kao ke ken keng kong kou ku kua kuai kuan kuang kui kun kuo
        ha hai han hang hao he hei hen heng hong hou hu hua huai huan huang hui hun huo
        ji jia jian jiang jiao jie jin jing jiong jiu ju juan jue jun
        qi qia qian qiang qiao qie qin qing qiong qiu qu quan que qun
        xi xia xian xiang xiao xie xin xing xiong xiu xu xuan xue xun
        zha zhai zhan zhang zhao zhe zhei zhen zheng zhi zhong zhou zhu zhua zhuai zhuan zhuang zhui zhun zhuo
        cha chai chan chang chao che chen cheng chi chong chou chu chua chuai chuan chuang chui chun chuo
        sha shai shan shang shao she shei shen sheng shi shou shu shua shuai shuan shuang shui shun shuo
        ran rang rao re ren reng ri rong rou ru rua ruan rui run ruo
        za zai zan zang zao ze zei zen zeng zi zong zou zu zuan zui zun zuo
        ca cai can cang cao ce cen ceng ci cong cou cu cuan cui cun cuo
        sa sai san sang sao se sen seng si song sou su suan sui sun suo
        ya yan yang yao ye yi yin ying yo yong you yu yuan yue yun
        wa wai wan wang wei wen weng wo wu
        """.strip().split("\\s+"));

    private PinyinNormalizer() {
    }

    static Optional<List<Syllable>> normalize(String text) {
        String spelling = Normalizer.normalize(
            text.strip().toLowerCase(Locale.ROOT).replace("u:", "ü").replace('v', 'ü'), Normalizer.Form.NFD);
        var result = new ArrayList<Syllable>();
        for (String word : SEPARATOR.split(spelling, -1)) {
            if (word.isEmpty() || !appendSyllables(word, result)) {
                return Optional.empty();
            }
        }
        return Optional.of(List.copyOf(result));
    }

    private static boolean appendSyllables(String word, List<Syllable> result) {
        var syllables = new Syllable[word.length()];
        var endPositions = new int[word.length()];

        // Prefer the longest valid syllable that still allows the remainder to be parsed.
        for (int start = word.length() - 1; start >= 0; start--) {
            if (start > 0 && "aoe".indexOf(word.charAt(start)) >= 0 && !isToneDigit(word.charAt(start - 1))) {
                continue;
            }
            int lastEnd = Math.min(word.length(), start + MAX_SYLLABLE_LENGTH);
            for (int end = lastEnd; end > start; end--) {
                if (end != word.length() && syllables[end] == null) {
                    continue;
                }
                Syllable syllable = parseSyllable(word.substring(start, end));
                if (syllable != null) {
                    syllables[start] = syllable;
                    endPositions[start] = end;
                    break;
                }
            }
        }
        if (syllables[0] == null) {
            return false;
        }
        for (int index = 0; index < word.length(); index = endPositions[index]) {
            result.add(syllables[index]);
        }
        return true;
    }

    private static Syllable parseSyllable(String segment) {
        char last = segment.charAt(segment.length() - 1);
        boolean numbered = isToneDigit(last);
        int length = numbered ? segment.length() - 1 : segment.length();
        int tone = numbered && last != '5' ? last - '0' : 0;
        int markedIndex = -1;
        var letters = new StringBuilder();

        for (int index = 0; index < length; index++) {
            char letter = segment.charAt(index);
            int mark = TONE_MARKS.indexOf(letter);
            int previous = letters.length() - 1;
            if (letter >= 'a' && letter <= 'z') {
                letters.append(letter);
            } else if (letter == '\u0308' && previous >= 0 && letters.charAt(previous) == 'u'
                && markedIndex != previous) {
                letters.setCharAt(previous, 'ü');
            } else if (letter == '\u0302' && previous >= 0 && letters.charAt(previous) == 'e'
                && markedIndex != previous) {
                letters.setCharAt(previous, 'ê');
            } else if (mark >= 0 && previous >= 0 && !numbered && markedIndex < 0) {
                markedIndex = previous;
                tone = mark + 1;
            } else {
                return null;
            }
        }

        String base = letters.toString();
        // After j/q/x/y, standard spelling omits the diaeresis on ü.
        if (base.length() >= 2 && "jqxy".indexOf(base.charAt(0)) >= 0 && base.charAt(1) == 'ü') {
            base = base.replace('ü', 'u');
        }
        if (!SYLLABLES.contains(base) || (markedIndex >= 0 && markedIndex != tonePosition(base))) {
            return null;
        }
        return new Syllable(base, tone);
    }

    private static boolean isToneDigit(char character) {
        return character >= '0' && character <= '5';
    }

    private static int tonePosition(String base) {
        for (char vowel : "aoeê".toCharArray()) {
            int index = base.indexOf(vowel);
            if (index >= 0) {
                return index;
            }
        }
        for (int index = base.length() - 1; index >= 0; index--) {
            if ("iuü".indexOf(base.charAt(index)) >= 0) {
                return index;
            }
        }
        return Math.max(base.lastIndexOf('m'), base.lastIndexOf('n'));
    }

    record Syllable(String spelling, int tone) {
    }
}
