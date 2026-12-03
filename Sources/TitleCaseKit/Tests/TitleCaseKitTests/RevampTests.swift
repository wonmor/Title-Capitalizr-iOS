import XCTest
@testable import TitleCaseKit

// APA 7 reference list (9.19): article and book titles in sentence case; capitalize after a colon.
final class APAReferenceTests: XCTestCase {
    func testColon() { eq(.apaReference, "Effects of Sleep on Memory: A Meta-Analysis", "Effects of sleep on memory: A meta-analysis") }
    func testAcronymKept() { eq(.apaReference, "Using fMRI in NASA Research", "Using fMRI in NASA research") }
}

// Harvard (Cite Them Right): sentence case, subtitle lowercase.
final class HarvardTests: XCTestCase {
    func testSubtitleLower() { eq(.harvard, "The Art of War: A New Translation", "The art of war: a new translation") }
}

// IEEE: lowercase articles, coordinating conjunctions and prepositions of three letters or fewer.
final class IEEETests: XCTestCase {
    func testShortPrepositions() { eq(.ieee, "deep learning for detection of faults in power grids", "Deep Learning for Detection of Faults in Power Grids") }
    func testLongPrepositionCapitalized() { eq(.ieee, "control with feedback from sensors", "Control With Feedback From Sensors") }
    func testAcronym() { eq(.ieee, "a CMOS sensor for the IoT", "A CMOS Sensor for the IoT") }
}

// ACS: lowercase articles, coordinating conjunctions, prepositions of any length, to.
final class ACSTests: XCTestCase {
    func testLongPrepositionLower() { eq(.acs, "the effect of temperature on reaction rates between metals", "The Effect of Temperature on Reaction Rates between Metals") }
    func testSubordinating() { eq(.acs, "what happens when water boils", "What Happens When Water Boils") }
}

// NLM / Vancouver: sentence case, lowercase after a colon.
final class NLMVancouverTests: XCTestCase {
    func testNLM() { eq(.nlm, "Machine Learning for COVID-19 Diagnosis: A Systematic Review", "Machine learning for COVID-19 diagnosis: a systematic review") }
    func testVancouver() { eq(.vancouver, "Aspirin and the Heart: A Trial", "Aspirin and the heart: a trial") }
}

final class TransformTests: XCTestCase {
    func testStartCase() { eq(.startCase, "the lord of the rings", "The Lord Of The Rings") }
    func testStartCaseKeepsBrand() { eq(.startCase, "using iphone and nasa data", "Using iPhone And NASA Data") }
    func testUpper() { eq(.upper, "the iPhone era", "THE IPHONE ERA") }
    func testLower() { eq(.lower, "The iPhone Era at www.Example.com", "the iphone era at www.Example.com") }
}

final class CatalogTests: XCTestCase {
    func testPickerCoversEveryGuide() { XCTAssertEqual(Set(StyleGuide.pickerOrder), Set(StyleGuide.allCases)); XCTAssertEqual(StyleGuide.pickerOrder.count, StyleGuide.allCases.count) }
    func testSearch() {
        XCTAssertTrue(StyleGuide.ieee.matches("science"))
        XCTAssertTrue(StyleGuide.bluebook.matches("legal"))
        XCTAssertFalse(StyleGuide.ap.matches("vancouver"))
    }
    func testFamilies() {
        XCTAssertEqual(StyleGuide.ap.family, .journalism)
        XCTAssertEqual(StyleGuide.bluebook.family, .legal)
        XCTAssertEqual(StyleGuide.vancouver.family, .science)
    }
}

final class WorkTypeTests: XCTestCase {
    func testDefaults() {
        XCTAssertEqual(WorkType.researchPaper.defaultGuide(field: .psychology), .apa)
        XCTAssertEqual(WorkType.essay.defaultGuide(field: .general), .mla)
        XCTAssertEqual(WorkType.essay.defaultGuide(field: .humanities), .mla)
        XCTAssertEqual(WorkType.bookFiction.defaultGuide(), .chicago)
        XCTAssertEqual(WorkType.news.defaultGuide(), .ap)
        XCTAssertEqual(WorkType.researchPaper.defaultGuide(field: .engineering), .ieee)
        XCTAssertEqual(WorkType.researchPaper.defaultGuide(field: .medicine), .ama)
        XCTAssertEqual(WorkType.essay.defaultGuide(field: .law), .bluebook)
        XCTAssertEqual(WorkType.email.defaultGuide(), .sentence)
    }
}

final class VariantTests: XCTestCase {
    func testShorterDropsFiller() {
        let v = TitleVariants.make("a study of sleep and memory in older adults", type: .researchPaper, guide: .apa)
        XCTAssertEqual(v.first, TitleVariant(kind: "Shorter", text: "Sleep and Memory in Older Adults"))
    }
    func testCapitalizedByEngine() {
        let v = TitleVariants.make("climate change", type: .essay, guide: .chicago)
        XCTAssertTrue(v.contains(TitleVariant(kind: "Classic", text: "On Climate Change")))
        XCTAssertTrue(v.contains(TitleVariant(kind: "Argument", text: "Why Climate Change Matters")))
    }
    func testEmpty() { XCTAssertTrue(TitleVariants.make("   ", type: .news, guide: .ap).isEmpty) }
}

final class HeadingTests: XCTestCase {
    func testMarkdownAndNumbered() {
        let doc = "# introduction to the study\n\nbody text stays. as is\n\n2.1 results for the main group\n"
        let out = BatchConverter.convert(doc, options: BatchOptions(mode: .headings)) { TitleCaseEngine.apply($0, guide: .apa) }
        XCTAssertEqual(out, "# Introduction to the Study\n\nbody text stays. as is\n\n2.1 Results for the Main Group\n")
    }
    func testParagraphNotTouched() {
        let doc = "\nthis is a paragraph that ends with a full stop.\n"
        XCTAssertEqual(DocumentHeadings.find(doc), [])
    }
}
