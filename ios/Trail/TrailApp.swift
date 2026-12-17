import SwiftUI
import PDFKit
import UniformTypeIdentifiers

struct Course: Identifiable, Codable {
    let id: UUID
    let name: String
    let sections: [[String]]
    var steps: [Int]

    static func words(_ text: String) -> [String] {
        text.components(separatedBy: CharacterSet.alphanumerics.inverted).filter { !$0.isEmpty }
    }

    init(name: String, notes: String, count: String) throws {
        let lines = notes.replacingOccurrences(of: #"(?<=[.!?])\s+"#, with: "\n", options: .regularExpression)
            .components(separatedBy: .newlines).map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { Self.words($0).count >= 2 }
        let n = count.isEmpty ? min(12,max(1,(lines.count+3)/4)) : Int(count) ?? 0
        guard notes.count <= 100000, n > 0, n <= lines.count else { throw NoteError.invalid }
        id = UUID()
        self.name = name.isEmpty ? "Мой конспект" : name
        sections = (0..<n).map { i in Array(lines[(i*lines.count/n)..<((i+1)*lines.count/n)]) }
        steps = Array(repeating: 0,count:n)
    }
}

enum NoteError: LocalizedError {
    case invalid, unreadable
    var errorDescription: String? {
        switch self {
        case .invalid: return "Проверьте текст и число разделов. В каждом разделе нужно хотя бы одно предложение. Предел — 100 000 символов."
        case .unreadable: return "Выберите текстовый PDF или файл UTF-8 размером до 20 МБ."
        }
    }
}

@main
struct TrailApp: App {
    var body: some Scene { WindowGroup { TrailView() } }
}

private let cream = Color(red:1,green:0.94,blue:0.82)
private let ink = Color(red:0.07,green:0.22,blue:0.19)
private let coral = Color(red:0.72,green:0.25,blue:0.14)

struct TrailView: View {
    @AppStorage("library") private var data = Data()
    @AppStorage("activeCourse") private var activeID = ""
    @State private var courses: [Course] = []
    @State private var importing = false
    @State private var lesson: Int?
    @State private var step = 0

    private var active: Int { courses.firstIndex { $0.id.uuidString == activeID } ?? 0 }
    func save() { if let encoded = try? JSONEncoder().encode(courses) { data = encoded } }
    func start(_ i:Int) {
        step = courses[active].steps[i] % courses[active].sections[i].count
        lesson = i
    }
    var body: some View {
        GeometryReader { geo in
            ZStack {
                Image("trail").resizable().scaledToFill().frame(width:geo.size.width,height:geo.size.height).clipped().ignoresSafeArea()
                if !courses.isEmpty {
                    let course = courses[active]
                    ScrollView {
                        VStack(spacing:20) {
                            if let i = lesson {
                                let lines = course.sections[i]
                                VStack {
                                    Button("← Карта") { lesson=nil }
                                    Text("Задание \(step+1) из \(lines.count)")
                                    ProgressView(value:Double(step+1),total:Double(lines.count))
                                }.panel()
                                Quiz(source:lines[step],facts:course.sections.flatMap {$0},typed:step%2==1) {
                                    courses[active].steps[i] = max(course.steps[i],step+1)
                                    save()
                                    if step+1 == lines.count { lesson=nil } else { step+=1 }
                                }.id("\(i)-\(step)").padding(.top,64)
                            } else {
                                VStack(spacing:12) {
                                    if courses.count>1 {
                                        Menu("Выбрать курс") {
                                            ForEach(courses) { c in Button(c.name) { activeID=c.id.uuidString } }
                                        }
                                    }
                                    Text(course.name).font(.system(.largeTitle,design:.rounded).bold())
                                    Button("↑ Загрузить конспект") { importing=true }
                                }.panel()
                                ForEach(course.sections.indices,id:\.self) { i in
                                    let lines=course.sections[i]
                                    let name=Course.words(lines[0]).prefix(5).joined(separator:" ")
                                    Button { start(i) } label: {
                                        Text((course.steps[i]==lines.count ? "✓ " : "\(i+1). ")+name)
                                            .font(.headline).panel()
                                    }.padding(i%2==0 ? .trailing : .leading,44)
                                }
                                VStack {
                                    let done=course.sections.indices.filter { course.steps[$0]==course.sections[$0].count }.count
                                    Text("Пройдено разделов: \(done) из \(course.sections.count)")
                                    ProgressView(value:Double(done),total:Double(course.sections.count))
                                    Button(done==course.sections.count ? "Повторить" : "Продолжить →") {
                                        start(course.sections.indices.first { course.steps[$0]<course.sections[$0].count } ?? 0)
                                    }.buttonStyle(.borderedProminent)
                                }.panel()
                            }
                        }.padding()
                    }
                }
            }
        }.tint(coral).onAppear {
            guard courses.isEmpty else { return }
            courses=(try? JSONDecoder().decode([Course].self,from:data)) ?? []
            if courses.isEmpty, let demo=try? Course(name:"Первые шаги в фотографии",notes:"Диафрагма регулирует количество света. Выдержка определяет время экспозиции. Фокусировка задаёт плоскость резкости.",count:"3") { courses=[demo] }
        }.sheet(isPresented:$importing) {
            ImportForm { c in courses.append(c);activeID=c.id.uuidString;save();importing=false }
        }
    }
}

private extension View {
    func panel() -> some View {
        self.padding(16).frame(maxWidth:.infinity).foregroundStyle(ink)
            .background(cream,in:RoundedRectangle(cornerRadius:22)).shadow(color:.black.opacity(0.13),radius:3,y:3)
    }
}

private struct Quiz: View {
    let source:String
    let facts:[String]
    let typed:Bool
    let next:()->Void
    @State private var choice=""
    @State private var feedback=""
    @State private var correct=false
    @State private var quote=false
    @State private var options:[String]=[]
    func definition(_ text: String) -> [String]? {
        for separator in [" — ", " – "] {
            let parts = text.trimmingCharacters(in: CharacterSet(charactersIn: ".!?")).components(separatedBy: separator)
            if parts.count == 2 && parts.allSatisfy({ !$0.isEmpty }) { return parts }
        }
        return nil
    }
    var relation: (String, String)? {
        let fact = source.trimmingCharacters(in: CharacterSet(charactersIn: ".!?"))
        for (connector, start) in [(" состоит из ", "Из чего состоит"), (" зависит от ", "От чего зависит"), (" приводит к ", "К чему приводит"), (" используется для ", "Для чего используется")] {
            if let range = fact.range(of: connector, options: .caseInsensitive), range.lowerBound != fact.startIndex, range.upperBound != fact.endIndex {
                return (start + " " + String(fact[..<range.lowerBound]) + "?", String(fact[range.upperBound...]))
            }
        }
        return nil
    }
    var answer: String { definition(source)?[1] ?? relation?.1 ?? source.trimmingCharacters(in: CharacterSet(charactersIn: ".!?")) }
    var distractors: [String] {
        var seen = Set([answer.lowercased()])
        return Array(facts.compactMap { definition($0)?[1] }.filter { seen.insert($0.lowercased()).inserted }.prefix(2))
    }
    var body: some View {
        VStack(alignment:.leading,spacing:14) {
            Text("Ответь по конспекту").font(.subheadline)
            Text(definition(source).map { "Что такое " + $0[0] + "?" } ?? relation?.0 ?? "Какое утверждение подтверждает конспект?").font(.title2.bold())
            if relation != nil || (definition(source) != nil && (typed || distractors.isEmpty)) { TextField("Ответ",text:$choice).textFieldStyle(.roundedBorder).disabled(correct) }
            else {
                ForEach(options,id:\.self) { word in
                    Button { choice=word;feedback="" } label: {
                        Text(word).frame(maxWidth:.infinity,alignment:.leading).padding()
                            .background(choice==word ? Color.mint.opacity(0.65) : Color.white.opacity(0.75),in:Capsule())
                    }.disabled(correct)
                }
            }
            DisclosureGroup("К конспекту",isExpanded:$quote) {Text(source)}
            if !feedback.isEmpty { Text(feedback) }
            Button(correct ? "Дальше →" : "Проверить") {
                if correct { next() }
                else {
                    correct=choice.trimmingCharacters(in:.whitespacesAndNewlines).caseInsensitiveCompare(answer) == .orderedSame
                    feedback=correct ? "Верно!" : "Попробуй ещё раз"
                }
            }.buttonStyle(.borderedProminent).disabled(choice.isEmpty)
        }.panel().onAppear {
            let alternatives = definition(source) == nil ? ["В конспекте сказано обратное: утверждение «" + answer + "» неверно."] : distractors
            options = (alternatives + [answer]).shuffled()
        }
    }
}

private struct ImportForm: View {
    let add:(Course)->Void
    @Environment(\.dismiss) private var dismiss
    @State private var name=""
    @State private var notes=""
    @State private var count=""
    @State private var error=""
    @State private var picker=false
    @State private var loading=false
    var body: some View {
        NavigationStack {
            Form {
                TextField("Название курса",text:$name)
                Button(loading ? "Читаю…" : "Выбрать PDF, TXT или Markdown") {picker=true}.disabled(loading)
                Section("Текст конспекта") { TextEditor(text:$notes).frame(minHeight:140) }
                TextField("Число разделов · авто",text:$count).keyboardType(.numberPad)
                if !error.isEmpty {Text(error)}
                Button("Создать курс") {
                    do {add(try Course(name:name,notes:notes,count:count))}
                    catch {self.error=error.localizedDescription}
                }.disabled(loading)
            }.navigationTitle("Новый конспект").toolbar {Button("Закрыть") {dismiss()} }
        }.fileImporter(isPresented:$picker,allowedContentTypes:[.pdf,.plainText,UTType(filenameExtension:"md") ?? .text]) { result in
            Task {
                loading=true
                defer { loading=false }
                do {
                    let url=try result.get()
                    notes=try await Task.detached {
                        let access=url.startAccessingSecurityScopedResource()
                        defer { if access { url.stopAccessingSecurityScopedResource() } }
                        guard (try url.resourceValues(forKeys:[.fileSizeKey]).fileSize ?? 0)<=20971520 else {throw NoteError.unreadable}
                        let text:String
                        if url.pathExtension.lowercased()=="pdf" {
                            guard let pdf=PDFDocument(url:url), let content=pdf.string else {throw NoteError.unreadable}
                            text=content
                        } else {text=try String(contentsOf:url,encoding:.utf8)}
                        guard !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,text.count<=100000 else {throw NoteError.invalid}
                        return text
                    }.value
                    if name.isEmpty {name=url.deletingPathExtension().lastPathComponent}
                    error=""
                } catch {self.error=error.localizedDescription}
            }
        }
    }
}
