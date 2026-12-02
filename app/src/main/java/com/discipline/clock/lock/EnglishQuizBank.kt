package com.discipline.clock.lock

import kotlin.random.Random

internal object EnglishQuizBank {
    data class Entry(val word: String, val phonetic: String, val pos: String, val meaning: String, val example: String)
    data class Question(val entry: Entry, val options: List<String>)

    fun nextQuestion(previousWords: Set<String>, random: Random = Random.Default): Question? {
        val entry = entries.filterNot { it.word in previousWords }.randomOrNull(random) ?: return null
        val distractors = entriesByPos.getValue(entry.pos).asSequence()
            .map { it.meaning }
            .filter { meaning ->
                // Exclude shared meaning-bearing characters to avoid near-synonymous choices.
                meaning != entry.meaning && meaning.none { it in entry.meaning && it in '一'..'龥' && it !in "的地了" }
            }
            .distinct()
            .toList()
            .shuffled(random)
            .take(3)
        return Question(entry, (distractors + entry.meaning).shuffled(random))
    }

    fun restoreQuestion(word: String, options: List<String>): Question? =
        entriesByWord[word]?.let { Question(it, options) }

    private fun entries(pos: String, source: String): List<Entry> = source.trimIndent().lineSequence().map { row ->
        val (word, phonetic, meaning, example) = row.split('|', limit = 4)
        Entry(word, "/$phonetic/", pos, meaning, example)
    }.toList()

    private val entries = entries("动词", """
        abandon|əˈbændən|放弃；抛弃|They abandoned the plan.
        absorb|əbˈzɔːrb|吸收|Plants absorb water through their roots.
        acknowledge|əkˈnɑːlɪdʒ|承认；确认收到|She acknowledged the mistake.
        acquire|əˈkwaɪər|获得；习得|You can acquire new skills at work.
        adapt|əˈdæpt|适应；改编|It took time to adapt to the new routine.
        allocate|ˈæləkeɪt|分配资源|We allocated more time to testing.
        anticipate|ænˈtɪsəpeɪt|预料|We anticipate a busy week.
        assess|əˈses|评估|Let's assess the damage first.
        assign|əˈsaɪn|指派；分配任务|The manager assigned me a task.
        clarify|ˈklærəfaɪ|澄清；说明|Could you clarify your last point?
        collaborate|kəˈlæbəreɪt|协作|The two teams collaborate closely.
        compensate|ˈkɑːmpənseɪt|补偿；赔偿|The airline compensated us for the delay.
        contradict|ˌkɑːntrəˈdɪkt|反驳；与……矛盾|The facts contradict his story.
        convince|kənˈvɪns|说服；使相信|She convinced me to try again.
        coordinate|koʊˈɔːrdəneɪt|协调|I coordinate deliveries for the team.
        decline|dɪˈklaɪn|下降；婉拒|Sales declined in April.
        demonstrate|ˈdemənstreɪt|演示；证明|He demonstrated how the tool works.
        detect|dɪˈtekt|察觉；检测到|The sensor detects smoke.
        distinguish|dɪˈstɪŋɡwɪʃ|区分|Can you distinguish the two sounds?
        distribute|dɪˈstrɪbjuːt|分发；配送|Volunteers distributed food.
        eliminate|ɪˈlɪməneɪt|消除；淘汰|This shortcut eliminates an extra step.
        encounter|ɪnˈkaʊntər|遇到；遭遇|We encountered a problem at checkout.
        enhance|ɪnˈhæns|增强；提升|Good lighting enhances the photo.
        establish|ɪˈstæblɪʃ|建立；确立|The team established clear rules.
        evaluate|ɪˈvæljueɪt|评价；衡量|We need to evaluate the results.
        exceed|ɪkˈsiːd|超过|Costs exceeded our budget.
        implement|ˈɪmplɪment|实施；执行|We'll implement the changes in May.
        imply|ɪmˈplaɪ|暗示；意味着|Her tone implied that she disagreed.
        induce|ɪnˈduːs|引起；诱发|The drug can induce sleep.
        interpret|ɪnˈtɜːrprət|解读；口译|How do you interpret this graph?
        justify|ˈdʒʌstəfaɪ|证明……合理|Can you justify the extra cost?
        maintain|meɪnˈteɪn|维持；保养|It's hard to maintain that pace.
        negotiate|nɪˈɡoʊʃieɪt|协商；谈判|They negotiated a better deal.
        obtain|əbˈteɪn|取得|You must obtain a permit.
        overlook|ˌoʊvərˈlʊk|忽略；俯瞰|We overlooked an important detail.
        participate|pɑːrˈtɪsəpeɪt|参与|Everyone can participate in the discussion.
        persuade|pərˈsweɪd|劝说|She persuaded him to stay.
        postpone|poʊˈspoʊn|推迟|Let's postpone the meeting until Friday.
        predict|prɪˈdɪkt|预测|It's hard to predict the weather.
        prioritize|praɪˈɔːrətaɪz|优先处理|We need to prioritize urgent requests.
        prohibit|proʊˈhɪbɪt|禁止|The rules prohibit smoking indoors.
        pursue|pərˈsuː|追求；从事|He decided to pursue a career in design.
        reconcile|ˈrekənsaɪl|调和；使一致|We need to reconcile the two reports.
        recruit|rɪˈkruːt|招募|The company is recruiting engineers.
        reduce|rɪˈduːs|减少|Bring a reusable cup to reduce waste.
        reinforce|ˌriːɪnˈfɔːrs|加强；加固|Examples reinforce the main point.
        reject|rɪˈdʒekt|拒绝；否决|The committee rejected the proposal.
        resolve|rɪˈzɑːlv|解决|We resolved the issue before noon.
        retain|rɪˈteɪn|保留；留住|Keep practicing to retain what you learn.
        revise|rɪˈvaɪz|修订；修改|She revised the draft after lunch.
        specify|ˈspesəfaɪ|明确说明|Please specify the delivery address.
        submit|səbˈmɪt|提交|Submit the form by Friday.
        summarize|ˈsʌməraɪz|概括；总结|Could you summarize the article?
        suspend|səˈspend|暂停；悬挂|The city suspended bus service.
        sustain|səˈsteɪn|维持；承受|The grant helped sustain the program.
        verify|ˈverəfaɪ|核实；验证|We verified the dates with the client.
        withdraw|wɪðˈdrɔː|撤回；提款|She withdrew her application.
        underestimate|ˌʌndərˈestəmeɪt|低估|Don't underestimate the cost of repairs.
        acknowledge receipt|əkˈnɑːlɪdʒ rɪˈsiːt|确认收悉|Please acknowledge receipt of this message.
        emphasize|ˈemfəsaɪz|强调|She emphasized the need for privacy.
        facilitate|fəˈsɪləteɪt|促进；使更容易|The new layout facilitates teamwork.
        regulate|ˈreɡjəleɪt|调节；监管|The device regulates water pressure.
        disclose|dɪsˈkloʊz|披露|She refused to disclose the source.
        monitor|ˈmɑːnɪtər|监测；跟踪|We monitor traffic throughout the day.
        consent|kənˈsent|同意；表示许可|Both parties consented to the change.
        propose|prəˈpoʊz|提出建议|She proposed a shorter meeting.
        inspect|ɪnˈspekt|检查；检验|A mechanic inspected the brakes.
        tolerate|ˈtɑːləreɪt|容忍；耐受|These plants tolerate cold weather.
    """) + entries("名词", """
        access|ˈækses|使用权；进入途径|Staff have access to the shared drive.
        achievement|əˈtʃiːvmənt|成就|Finishing the course was a real achievement.
        agenda|əˈdʒendə|议程|Budget changes are on the agenda.
        alternative|ɔːlˈtɜːrnətɪv|替代选项|Is there a cheaper alternative?
        assumption|əˈsʌmpʃən|假设；想当然的判断|The plan rests on a false assumption.
        awareness|əˈwernəs|意识；认识|The campaign raised awareness of food waste.
        barrier|ˈbæriər|障碍；屏障|Language can be a barrier.
        capacity|kəˈpæsəti|容量；承载能力|This room has a capacity of forty.
        circumstance|ˈsɜːrkəmstæns|情形；境况|We make exceptions in unusual circumstances.
        commitment|kəˈmɪtmənt|承诺；投入|Learning a language takes commitment.
        consent form|kənˈsent fɔːrm|知情同意书|Please sign the consent form.
        consequence|ˈkɑːnsəkwens|后果|One consequence was a rise in prices.
        constraint|kənˈstreɪnt|限制条件|Time is our biggest constraint.
        controversy|ˈkɑːntrəvɜːrsi|争议|The decision sparked controversy.
        criterion|kraɪˈtɪriən|评判标准|Cost is only one criterion.
        curiosity|ˌkjʊriˈɑːsəti|好奇心|She opened the box out of curiosity.
        deadline|ˈdedlaɪn|截止时间|The deadline is next Tuesday.
        demand|dɪˈmænd|需求；强烈要求|Demand for new bikes rose sharply.
        discount|ˈdɪskaʊnt|折扣|Students get a ten percent discount.
        efficiency|ɪˈfɪʃənsi|效率|Automation improved efficiency.
        estimate|ˈestəmət|估算；预估报价|They gave us an estimate for the repair.
        evidence|ˈevɪdəns|证据|We found no evidence of a leak.
        exception|ɪkˈsepʃən|例外|Every rule has an exception.
        expectation|ˌekspekˈteɪʃən|期望；预期|The film exceeded my expectations.
        expense|ɪkˈspens|费用；开支|Travel is our biggest expense.
        feedback|ˈfiːdbæk|反馈|I'd like some feedback on my draft.
        flexibility|ˌfleksəˈbɪləti|灵活性|Remote work gives me more flexibility.
        framework|ˈfreɪmwɜːrk|框架；体系|The report proposes a legal framework.
        funding|ˈfʌndɪŋ|资金支持|The project lost its funding.
        guideline|ˈɡaɪdlaɪn|指导原则|Follow the safety guidelines.
        habit|ˈhæbɪt|习惯|Reading before bed is a good habit.
        hardship|ˈhɑːrdʃɪp|困苦；艰难|Many families faced financial hardship.
        incentive|ɪnˈsentɪv|激励因素；奖励|Free shipping is an incentive to buy more.
        insight|ˈɪnsaɪt|洞察；深入理解|The survey gave us insight into user needs.
        inventory|ˈɪnvəntɔːri|库存；清单|We check our inventory every Friday.
        liability|ˌlaɪəˈbɪləti|法律责任；债务|The contract limits our liability.
        likelihood|ˈlaɪklihʊd|可能性|There's little likelihood of rain.
        milestone|ˈmaɪlstoʊn|里程碑|The first sale was a major milestone.
        misunderstanding|ˌmɪsʌndərˈstændɪŋ|误解|A misunderstanding caused the delay.
        objective|əbˈdʒektɪv|目标|Our main objective is to reduce waste.
        outcome|ˈaʊtkʌm|结果；成效|We discussed the likely outcome.
        perspective|pərˈspektɪv|视角；看法|Try to see it from her perspective.
        policy|ˈpɑːləsi|政策；规定|The company changed its travel policy.
        preference|ˈprefərəns|偏好|Do you have a seating preference?
        procedure|prəˈsiːdʒər|程序；步骤|Follow the standard procedure.
        proposal|prəˈpoʊzəl|提案；建议|I sent the proposal to the client.
        refund|ˈriːfʌnd|退款|Can I get a full refund?
        reputation|ˌrepjəˈteɪʃən|声誉|The shop has a reputation for fast service.
        requirement|rɪˈkwaɪərmənt|要求；必要条件|Experience is a requirement for this role.
        resilience|rɪˈzɪliəns|韧性；恢复力|The team showed resilience after the loss.
        resource|ˈriːsɔːrs|资源|The library is a valuable resource.
        revenue|ˈrevənuː|营收；财政收入|Ticket sales generate most of our revenue.
        shortage|ˈʃɔːrtɪdʒ|短缺|There's a shortage of clean water.
        strategy|ˈstrætədʒi|策略|Their pricing strategy worked well.
        subsidy|ˈsʌbsədi|补贴|The city offers a housing subsidy.
        supervisor|ˈsuːpərvaɪzər|主管；监督人|Ask your supervisor for approval.
        tendency|ˈtendənsi|倾向|I have a tendency to work late.
        trade-off|ˈtreɪd ɔːf|权衡；取舍|There's a trade-off between price and speed.
        transition|trænˈzɪʃən|过渡；转变|The transition to online sales took a year.
        uncertainty|ʌnˈsɜːrtənti|不确定性|There's still uncertainty about the date.
        warranty|ˈwɔːrənti|保修；质量保证|The laptop comes with a one-year warranty.
        workload|ˈwɜːrkloʊd|工作量|My workload is lighter this week.
        yield|jiːld|产量；收益率|The new seeds gave a higher yield.
        receipt|rɪˈsiːt|收据|Keep the receipt in case you return it.
        deadline extension|ˈdedlaɪn ɪkˈstenʃən|延长截止时间|We asked for a deadline extension.
        consensus|kənˈsensəs|共识|The committee finally reached a consensus.
        discrepancy|dɪˈskrepənsi|不一致；差异|I noticed a discrepancy in the totals.
        venue|ˈvenjuː|活动场地|The venue is near the station.
    """) + entries("形容词", """
        accurate|ˈækjərət|准确的|The forecast was surprisingly accurate.
        adequate|ˈædɪkwət|足够的；合格的|We have adequate space for ten people.
        ambiguous|æmˈbɪɡjuəs|有歧义的|The instructions are ambiguous.
        apparent|əˈpærənt|明显的；表面上的|The cause soon became apparent.
        appropriate|əˈproʊpriət|合适的|Is that tone appropriate for the audience?
        arbitrary|ˈɑːrbətreri|武断的；随意设定的|The cut-off date seems arbitrary.
        beneficial|ˌbenɪˈfɪʃəl|有益的|Daily walks are beneficial to your health.
        capable|ˈkeɪpəbəl|有能力的|She's capable of running the team.
        cautious|ˈkɔːʃəs|谨慎的|Be cautious when crossing the road.
        coherent|koʊˈhɪrənt|连贯的；条理清楚的|He gave a coherent account of what happened.
        compatible|kəmˈpætəbəl|兼容的；相容的|Is the charger compatible with my phone?
        compelling|kəmˈpelɪŋ|令人信服的；引人入胜的|She made a compelling case for a redesign.
        comprehensive|ˌkɑːmprɪˈhensɪv|全面的|The guide provides a comprehensive overview.
        concise|kənˈsaɪs|简明扼要的|Keep your answer concise.
        confidential|ˌkɑːnfɪˈdenʃəl|保密的|The report is strictly confidential.
        consistent|kənˈsɪstənt|一致的；稳定的|The results were consistent across all three trials.
        controversial|ˌkɑːntrəˈvɜːrʃəl|有争议的|It remains a controversial decision.
        crucial|ˈkruːʃəl|至关重要的|Clear communication is crucial.
        deliberate|dɪˈlɪbərət|故意的；深思熟虑的|It was a deliberate choice.
        efficient|ɪˈfɪʃənt|高效的|This route is more efficient.
        eligible|ˈelɪdʒəbəl|符合资格的|Are you eligible for a refund?
        essential|ɪˈsenʃəl|必不可少的|Clean water is essential.
        excessive|ɪkˈsesɪv|过量的；过度的|Avoid excessive noise at night.
        feasible|ˈfiːzəbəl|可行的|Is it feasible to finish by Friday?
        flexible|ˈfleksəbəl|灵活的；可弯曲的|My hours are flexible.
        gradual|ˈɡrædʒuəl|逐步的|We saw a gradual improvement.
        implicit|ɪmˈplɪsɪt|含蓄的；未明言的|The offer came with implicit conditions.
        inevitable|ɪnˈevɪtəbəl|不可避免的|Some delays are inevitable.
        initial|ɪˈnɪʃəl|最初的|The initial estimate was too low.
        intact|ɪnˈtækt|完好无损的|The glass arrived intact.
        legitimate|ləˈdʒɪtəmət|合法的；正当的|That's a legitimate concern.
        marginal|ˈmɑːrdʒɪnəl|微小的；边缘的|The new model offers only marginal gains.
        mature|məˈtʊr|成熟的|She gave a mature response to criticism.
        mutual|ˈmjuːtʃuəl|相互的；共同的|The agreement is based on mutual trust.
        neutral|ˈnuːtrəl|中立的；中性的|Use a neutral tone in the email.
        obsolete|ˌɑːbsəˈliːt|淘汰的；过时的|That software is now obsolete.
        optional|ˈɑːpʃənəl|可选的|The final question is optional.
        overdue|ˌoʊvərˈduː|逾期的|Your payment is two days overdue.
        persuasive|pərˈsweɪsɪv|有说服力的|It was a persuasive argument.
        precise|prɪˈsaɪs|精确的|We need the precise dimensions.
        prevalent|ˈprevələnt|普遍存在的|This pattern is prevalent in large cities.
        reluctant|rɪˈlʌktənt|不情愿的|He was reluctant to ask for help.
        remote|rɪˈmoʊt|偏远的；远程的|They live in a remote village.
        representative|ˌreprɪˈzentətɪv|具有代表性的|We collected a representative sample.
        substantial|səbˈstænʃəl|大量的；可观的|The update saved a substantial amount of time.
        sustainable|səˈsteɪnəbəl|可持续的|Cycling is a sustainable way to commute.
        temporary|ˈtempəreri|临时的|We found a temporary solution.
        transparent|trænsˈperənt|透明的；公开的|The selection process should be transparent.
        urgent|ˈɜːrdʒənt|紧急的|I need help with an urgent request.
        valid|ˈvælɪd|有效的；合理的|Your ticket is valid until Friday.
        versatile|ˈvɜːrsətəl|用途广泛的；多才多艺的|This pan is surprisingly versatile.
        vulnerable|ˈvʌlnərəbəl|易受伤害的|Young plants are vulnerable to frost.
    """) + entries("副词", """
        accordingly|əˈkɔːrdɪŋli|相应地；照着做|The date changed, so we adjusted accordingly.
        apparently|əˈpærəntli|看来；据说|Apparently, the store closes at six.
        barely|ˈberli|勉强；几乎不|I could barely hear her.
        consequently|ˈkɑːnsəkwentli|因此；结果|We missed the train and consequently arrived late.
        deliberately|dɪˈlɪbərətli|故意地|She deliberately left the door open.
        eventually|ɪˈventʃuəli|最终|We eventually found the missing key.
        frequently|ˈfriːkwəntli|频繁地|The app is updated frequently.
        gradually|ˈɡrædʒuəli|逐渐地|The sky gradually grew darker.
        merely|ˈmɪrli|仅仅|I was merely asking a question.
        noticeably|ˈnoʊtɪsəbli|明显地|The room grew noticeably warmer.
        presumably|prɪˈzuːməbli|想必；据推测|Presumably, she left before noon.
        roughly|ˈrʌfli|大约；粗略地|The trip takes roughly an hour.
        simultaneously|ˌsaɪməlˈteɪniəsli|同时地|The two sessions run simultaneously.
        strictly|ˈstrɪktli|严格地|Parking here is strictly prohibited.
        thoroughly|ˈθɜːroʊli|彻底地|Wash the fruit thoroughly.
        unexpectedly|ˌʌnɪkˈspektɪdli|出乎意料地|The meeting ended unexpectedly early.
        virtually|ˈvɜːrtʃuəli|几乎；实际上|The two versions are virtually identical.
        willingly|ˈwɪlɪŋli|心甘情愿地|She willingly volunteered to help.
    """) + entries("动词短语", """
        back up|bæk ʌp|备份；支持|Back up your files before the update.
        break down|breɪk daʊn|分解；出故障|Let's break the task down into smaller steps.
        bring up|brɪŋ ʌp|提起话题；抚养|She brought up the budget at the meeting.
        call off|kɔːl ɔːf|取消|They called off the match because of rain.
        check in with|tʃek ɪn wɪð|联系并了解近况|I'll check in with you after lunch.
        come across|kʌm əˈkrɔːs|偶然遇见或发现|I came across an old photo.
        come up with|kʌm ʌp wɪð|想出；提出|Can you come up with a better title?
        count on|kaʊnt ɑːn|指望；依靠|You can count on me for help.
        cut back on|kʌt bæk ɑːn|削减；减少用量|I'm trying to cut back on coffee.
        draw up|drɔː ʌp|拟订；起草|We need to draw up a contract.
        drop by|drɑːp baɪ|顺道拜访|Feel free to drop by after work.
        fall behind|fɔːl bɪˈhaɪnd|落在后面；进度滞后|We fell behind on the schedule.
        figure out|ˈfɪɡjər aʊt|弄明白；想出办法|I finally figured out how it works.
        fill in for|fɪl ɪn fɔːr|临时代替|Can you fill in for me on Friday?
        follow through on|ˈfɑːloʊ θruː ɑːn|把承诺或计划贯彻到底|She followed through on her promise.
        get around to|ɡet əˈraʊnd tuː|终于抽出时间做|I finally got around to sorting the photos.
        get the hang of|ɡet ðə hæŋ əv|摸到……的窍门|You'll get the hang of it soon.
        go over|ɡoʊ ˈoʊvər|仔细查看；复习|Let's go over the numbers together.
        iron out|ˈaɪərn aʊt|处理掉细节问题|We need to iron out a few wrinkles.
        keep up with|kiːp ʌp wɪð|跟上；跟进|It's hard to keep up with all the changes.
        look into|lʊk ˈɪntuː|调查；了解|We'll look into the complaint.
        make up for|meɪk ʌp fɔːr|弥补|We worked late to make up for lost time.
        narrow down|ˈnæroʊ daʊn|缩小范围|We've narrowed the list down to three.
        pay off|peɪ ɔːf|取得回报；还清|All that practice finally paid off.
        put up with|pʊt ʌp wɪð|忍受；容忍|I can't put up with the noise any longer.
        rule out|ruːl aʊt|排除可能性|We can't rule out a billing error.
        run into|rʌn ˈɪntuː|碰见；遇到困难|We ran into problems during testing.
        run out of|rʌn aʊt əv|用完；耗尽|We ran out of paper.
        set aside|set əˈsaɪd|留出；暂放一边|Set aside half an hour to read.
        sort out|sɔːrt aʊt|理清；解决|Let's sort out the seating arrangements.
        speak up|spiːk ʌp|大声说；勇于表达|Please speak up so everyone can hear.
        step down|step daʊn|辞职；卸任|He stepped down as chair last May.
        take over|teɪk ˈoʊvər|接手；接管|She took over the project in June.
        touch base|tʌtʃ beɪs|简短联系以同步情况|Let's touch base next week.
        turn down|tɜːrn daʊn|调低；拒绝|Please turn down the volume.
        wrap up|ræp ʌp|收尾；结束|Let's wrap up the meeting by four.
        zero in on|ˈzɪroʊ ɪn ɑːn|集中注意力于|The team zeroed in on the main cause.
        move forward with|muːv ˈfɔːrwərd wɪð|继续推进|We decided to move forward with the plan.
    """)

    private val entriesByWord = entries.associateBy { it.word }
    private val entriesByPos = entries.groupBy { it.pos }
}
