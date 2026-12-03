import XCTest
@testable import TitleCaseKit

/// The shared parity fixture (repo fixtures/parity.json) used by the Android Kotlin port.
/// Regenerate after an engine change: TC_WRITE_FIXTURES=1 swift test --filter FixtureTests
final class FixtureTests: XCTestCase {

    static let titles: [String] = [
        "the quick brown fox jumps over the lazy dog", "a tale of two cities", "gone with the wind", "what is it for",
        "the man in the high castle", "of mice and men", "life as we know it", "how to log in to your account",
        "a study of self-report measures", "effects of sleep on memory: a meta-analysis", "learning from mistakes with children",
        "the role of anxiety in up-to-date models", "what it is and is not", "if only: a review", "mindfulness as a practice",
        "toward a theory of mind", "grief—a qualitative study", "the sound and the fury", "a walk through the woods",
        "life between buildings", "what to expect when you're expecting", "a self-sustaining system", "anti-inflammatory drugs in pre-war europe",
        "twenty-first century skills", "so you want to be a writer", "yet another day", "the down side of the past",
        "set up your mac", "top 10 tips for 2026", "THE ECONOMICS OF NASA AND THE FBI", "using chatgpt and openai on iphone and ipad",
        "who is us and what is who", "i think i'm in love", "rock 'n' roll is here to stay", "visit www.example.com or email me@example.com",
        "e.g. the u.s. economy vs. the u.k. economy", "machine learning for covid-19 diagnosis: a systematic review",
        "deep learning-based detection of lung nodules in ct scans", "the effect of temperature on reaction rates in aqueous solution",
        "between the world and me", "where the wild things are", "the old man and the sea", "once upon a time in hollywood",
        "  extra   spaces   inside  ", "self-driving cars and the law: liability without fault", "a farewell to arms",
        "is this the end? a new beginning", "climate change - a primer", "out of the shadows", "through the looking-glass",
        "the state v. jones", "brown v. board of education of topeka", "a/b testing for start-ups", "e-mail etiquette in the 21st century",
        "mcdonald's and the iphone era", "she said: no!", "while you were sleeping", "because of winn-dixie",
        "what we talk about when we talk about love", "harry potter and the chamber of secrets", "",
    ]

    static let drafts: [String] = [
        "a study of sleep and memory in older adults", "climate change", "the hidden cost of free apps: privacy",
        "an investigation into remote work productivity.", "Why NASA matters",
    ]

    static let documents: [String] = [
        "# introduction to the study\n\nThis is body text. it stays as is.\n\n## methods and materials\n\nmore text here.\n",
        "1. background of the problem\n\nBody text that is long enough to be a paragraph and ends with a full stop.\n\n2.1 results for the main group\n\nIV. discussion and future work\n",
        "a heading without blank line\nbody text follows immediately.\n\nreal heading here\n\nshort line ending in comma,\n",
    ]

    static func build() -> [String: Any] {
        let dict = CustomDictionary(words: ["Winn-Dixie", "Hollywood", "Topeka"])
        var cases: [[String: Any]] = []
        for t in titles {
            for g in StyleGuide.allCases {
                let r = TitleCaseEngine.convert(t, guide: g)
                cases.append(["input": t, "guide": g.rawValue, "dict": false, "output": r.text,
                              "rules": r.words.map(\.rule.rawValue), "explanations": r.words.map(\.explanation), "notes": r.notes])
            }
        }
        for t in ["because of winn-dixie", "once upon a time in hollywood", "brown v. board of education of topeka"] {
            for g in [StyleGuide.apa, .sentence, .chicago] {
                let r = TitleCaseEngine.convert(t, guide: g, dictionary: dict)
                cases.append(["input": t, "guide": g.rawValue, "dict": true, "output": r.text,
                              "rules": r.words.map(\.rule.rawValue), "explanations": r.words.map(\.explanation), "notes": r.notes])
            }
        }
        var defaults: [[String: String]] = []
        for w in WorkType.allCases { for f in Field.allCases { defaults.append(["work": w.rawValue, "field": f.rawValue, "guide": w.defaultGuide(field: f).rawValue]) } }
        var variants: [[String: Any]] = []
        for d in drafts { for w in WorkType.allCases { for g in [StyleGuide.apa, .sentence, .chicago] {
            let v = TitleVariants.make(d, type: w, guide: g)
            variants.append(["draft": d, "work": w.rawValue, "guide": g.rawValue, "kinds": v.map(\.kind), "texts": v.map(\.text)])
        } } }
        var docs: [[String: Any]] = []
        for d in documents {
            docs.append(["input": d, "guide": "apa", "headings": DocumentHeadings.find(d).map { [$0.line] }.flatMap { $0 },
                         "output": BatchConverter.convert(d, options: BatchOptions(mode: .headings)) { TitleCaseEngine.apply($0, guide: .apa) }])
        }
        var tools: [[String: String]] = []
        for t in ["hello world. this is NASA's test", "HTMLParser for json_data-files", "Crème brûlée & “quotes” -- 10-20 ... '90s",
                  "  lots   of\tspace  \nsecond   line ", "it's a dog's life"] {
            for tool in TextTool.allCases { tools.append(["input": t, "tool": tool.rawValue, "output": tool.apply(t)]) }
        }
        var batch: [[String: Any]] = []
        for (text, mode) in [("the first line\n\nsecond line here\r\n  indented third", BatchMode.lines),
                             ("my_holiday-photos.final.jpeg\nreport for the board.pdf\nnoextension_file", .fileNames),
                             ("id,title,notes\n1,the great gatsby,\"a, b\"\n2,\"of mice and men\",x\n", .csvColumn)] {
            batch.append(["input": text, "mode": mode.rawValue, "column": 1, "header": true,
                          "output": BatchConverter.convert(text, options: BatchOptions(mode: mode, csvColumn: 1)) { TitleCaseEngine.apply($0, guide: .chicago) }])
        }
        let guides: [[String: Any]] = StyleGuide.allCases.map {
            ["id": $0.rawValue, "displayName": $0.displayName, "shortName": $0.shortName, "family": $0.family.rawValue,
             "summary": $0.summary, "free": $0.isFree, "ambiguities": $0.ambiguities]
        }
        return ["version": 1, "guides": guides, "pickerOrder": StyleGuide.pickerOrder.map(\.rawValue), "cases": cases,
                "defaults": defaults, "variants": variants, "documents": docs, "tools": tools, "batch": batch]
    }

    static var fixtureURL: URL {
        URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent().appendingPathComponent("fixtures/parity.json")
    }

    func testFixtureMatchesEngine() throws {
        let data = try JSONSerialization.data(withJSONObject: Self.build(), options: [.prettyPrinted, .sortedKeys, .withoutEscapingSlashes])
        if ProcessInfo.processInfo.environment["TC_WRITE_FIXTURES"] == "1" {
            try data.write(to: Self.fixtureURL)
            return
        }
        let committed = try Data(contentsOf: Self.fixtureURL)
        let a = try JSONSerialization.jsonObject(with: committed) as! NSDictionary
        let b = try JSONSerialization.jsonObject(with: data) as! NSDictionary
        XCTAssertEqual(a, b, "fixtures/parity.json is stale: regenerate with TC_WRITE_FIXTURES=1")
    }
}
