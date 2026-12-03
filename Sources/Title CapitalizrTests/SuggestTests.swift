import XCTest
import TitleCaseKit
@testable import Title_Capitalizr

@MainActor
final class SuggestTests: XCTestCase {
    private func req(_ source: String, _ work: WorkType = .researchPaper, guide: StyleGuide = .apa) -> SuggestRequest {
        SuggestRequest(source: source, work: work, field: .psychology, audience: "clinicians", tones: [.academic],
                       guide: guide, dictionary: CustomDictionary())
    }

    func testEngineDecidesCapitalization() {
        let r = req("sleep and memory")
        let out = TitleSuggester.finish([(group: "Academic", text: "THE EFFECTS OF SLEEP ON MEMORY IN OLDER ADULTS."),
                                         (group: "Academic", text: "the effects of sleep on memory in older adults")],
                                        properNouns: [], request: r)
        XCTAssertEqual(out.map(\.text), ["The Effects of Sleep on Memory in Older Adults"])
        XCTAssertTrue(out.allSatisfy(\.isAI))
    }

    func testProperNounsKeptInSentenceCase() {
        let r = req("climate", .news, guide: .sentence)
        let out = TitleSuggester.finish([(group: "Newspaper", text: "Paris Agreement Targets Slip as Emissions Rise")],
                                        properNouns: ["Paris Agreement"], request: r)
        XCTAssertEqual(out.first?.text, "Paris Agreement targets slip as emissions rise")
    }

    func testEchoOfSourceDropped() {
        let r = req("sleep and memory")
        XCTAssertTrue(TitleSuggester.finish([(group: "Academic", text: "Sleep And Memory")], properNouns: [], request: r).isEmpty)
    }

    func testPromptCarriesWorkFieldAudience() {
        let r = req("we studied sleep in 200 older adults over six months and found that memory improved with consistent bedtimes")
        XCTAssertTrue(r.isAbstract)
        let i = TitleSuggester.instructions(r)
        XCTAssertTrue(i.contains("research paper"))
        XCTAssertTrue(i.contains("psychology"))
        XCTAssertTrue(i.contains("clinicians"))
        XCTAssertTrue(TitleSuggester.prompt(r).hasPrefix("Suggest titles for this text"))
    }

    func testRuleBasedFallback() {
        let out = TitleSuggester.ruleBased(req("a study of sleep and memory", .essay))
        XCTAssertFalse(out.isEmpty)
        XCTAssertTrue(out.allSatisfy { !$0.isAI })
    }

    func testQuota() {
        let d = UserDefaults(suiteName: "quota-test-\(UUID())")!
        let now = Date()
        XCTAssertEqual(SuggestQuota.remaining(defaults: d, now: now), 3)
        SuggestQuota.consume(defaults: d, now: now); SuggestQuota.consume(defaults: d, now: now)
        XCTAssertEqual(SuggestQuota.remaining(defaults: d, now: now), 1)
        XCTAssertEqual(SuggestQuota.remaining(defaults: d, now: now.addingTimeInterval(86_400 * 2)), 3)
    }

    func testWorkSwitchPicksDefaultGuide() {
        XCTAssertEqual(WorkType.news.defaultGuide(), .ap)
        XCTAssertEqual(SuggestTone.defaults(for: .news), [.newspaper, .seo])
    }
}
