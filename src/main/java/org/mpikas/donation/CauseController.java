
package org.mpikas.donation;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class CauseController {

    private final MediaAssetRepository mediaAssetRepository;
    private final Map<String, CausePage> causes = new LinkedHashMap<>();

    public CauseController(MediaAssetRepository mediaAssetRepository) {
        this.mediaAssetRepository = mediaAssetRepository;

        addCause(
                "education",
                "Education",
                "Opening doors through education.",
                "Education can open doors to employment, independence, and a better quality of life. However, financial difficulties and limited access to educational resources can prevent many students from reaching their full potential.",
                List.of(
                        "Support access to educational materials, books, and stationery.",
                        "Encourage students from economically disadvantaged families to continue their education.",
                        "Promote digital literacy and essential learning skills.",
                        "Explore scholarship assistance and educational support programmes.",
                        "Encourage awareness about the importance of education."
                ),
                "Our goal is to help reduce educational barriers, encourage lifelong learning, and give students the confidence and resources to pursue their ambitions.",
                "Your contribution can help us work towards a future where financial hardship does not stand in the way of learning.",
                "Together, let's make education more accessible."
        );

        addCause(
                "healthcare",
                "Healthcare",
                "Supporting healthier communities.",
                "Access to healthcare and reliable health information can make a significant difference to individuals and families. Financial constraints and limited awareness may prevent people from seeking timely care.",
                List.of(
                        "Encourage health awareness and preventive healthcare education.",
                        "Support community health camps and medical outreach initiatives where feasible.",
                        "Explore assistance for essential medical needs among eligible beneficiaries.",
                        "Promote awareness of hygiene, nutrition, and healthy living.",
                        "Encourage access to information about available healthcare services."
                ),
                "We aspire to help communities make informed health decisions and improve access to appropriate healthcare resources.",
                "Your support can help us work towards healthier, better-informed communities.",
                "Together, let's make well-being a priority."
        );

        addCause(
                "sports",
                "Sports Development",
                "Building confidence through sport.",
                "Sports contribute to physical fitness, emotional well-being, and personal development. However, the cost of equipment, limited facilities, and a lack of opportunities can make participation difficult for some young people.",
                List.of(
                        "Encourage participation in sports and physical activities.",
                        "Explore support for sports equipment and essential playing materials.",
                        "Promote local sporting events and community competitions.",
                        "Encourage teamwork, discipline, and healthy lifestyles.",
                        "Help young people explore and develop their sporting abilities."
                ),
                "Our goal is to encourage healthier lifestyles, build confidence among young people, and make sporting opportunities more accessible.",
                "Your contribution can help us work towards a community where young talent has the opportunity to grow.",
                "Together, let's give potential a chance to shine."
        );

        addCause(
                "women-empowerment",
                "Women Empowerment",
                "Creating opportunities for women.",
                "When women have access to education, skills, and opportunities, they can strengthen their families and communities. Barriers to training, employment, and participation can limit these opportunities.",
                List.of(
                        "Encourage vocational training and practical skill development.",
                        "Explore opportunities for tailoring, digital literacy, and other livelihood skills.",
                        "Promote awareness of women's rights, dignity, and equal opportunities.",
                        "Support initiatives that encourage entrepreneurship and self-reliance.",
                        "Encourage women's participation in community development."
                ),
                "We aspire to help women develop useful skills, strengthen their independence, and access opportunities for personal and economic growth.",
                "Your support can help us work towards a future where women have greater opportunities to learn, lead, and succeed.",
                "Together, let's turn opportunity into empowerment."
        );

        addCause(
                "community-welfare",
                "Community Welfare",
                "Stronger communities start with care.",
                "Economic hardship, social barriers, and unexpected difficulties can affect people's ability to meet their basic needs. Community support can help individuals and families navigate these challenges with dignity.",
                List.of(
                        "Identify community needs and explore appropriate support initiatives.",
                        "Encourage assistance for disadvantaged individuals and families.",
                        "Support access to essential supplies and basic necessities where feasible.",
                        "Promote social inclusion, awareness, and community participation.",
                        "Encourage partnerships and volunteer involvement in welfare activities."
                ),
                "Our goal is to contribute to a more supportive society where people facing difficulties can access assistance and opportunities to improve their circumstances.",
                "Your contribution can help us work towards a more inclusive and compassionate community.",
                "Together, let's ensure that no one is overlooked."
        );

        addCause(
                "elderly-support",
                "Elderly Support",
                "Respect, dignity, and care at every age.",
                "Some older people experience loneliness, financial difficulties, limited mobility, or challenges accessing essential services. Compassionate community support can help address these needs.",
                List.of(
                        "Explore assistance for essential supplies and everyday needs.",
                        "Encourage social interaction and companionship for senior citizens.",
                        "Promote awareness of elderly welfare and dignity.",
                        "Support initiatives that help older people access relevant community services.",
                        "Encourage respect, inclusion, and intergenerational relationships."
                ),
                "We aspire to contribute to a society where older people feel respected, supported, and connected to their communities.",
                "Your support can help us work towards a future where growing older never means being forgotten.",
                "Together, let's make care and dignity a priority."
        );

        addCause(
                "hunger-relief",
                "Hunger Relief",
                "Helping bring food support to those in need.",
                "Food insecurity can affect health, education, productivity, and overall quality of life. Families facing financial difficulties may struggle to obtain sufficient food and other essential supplies.",
                List.of(
                        "Explore food distribution and community meal initiatives.",
                        "Support the provision of essential groceries to eligible families.",
                        "Encourage community participation in hunger-relief efforts.",
                        "Promote awareness of food insecurity and responsible food use.",
                        "Explore partnerships that can help deliver food assistance effectively."
                ),
                "Our goal is to help vulnerable individuals and families access essential food support while promoting dignity and community solidarity.",
                "Your contribution can help us work towards a community where access to food is treated with care and compassion.",
                "Together, let's share nourishment and hope."
        );

        addCause(
                "livelihoods",
                "Small Business & Livelihoods",
                "Encouraging skills and sustainable livelihoods.",
                "Small businesses and self-employment can provide important sources of income for families and communities. However, limited skills, resources, and access to opportunities may make it difficult for individuals to establish or grow a livelihood.",
                List.of(
                        "Encourage vocational training and employment-related skills.",
                        "Explore initiatives that support entrepreneurship and self-employment.",
                        "Promote financial awareness and basic business skills.",
                        "Encourage opportunities for small business development.",
                        "Explore suitable partnerships and livelihood support programmes."
                ),
                "We aspire to help individuals develop practical skills, explore sustainable income opportunities, and work towards greater financial independence.",
                "Your support can help us work towards a future where people have more opportunities to build their own livelihoods.",
                "Together, let's turn skills into opportunities."
        );
    }

    @GetMapping("/causes/{slug}")
    public String showCause(
            @PathVariable String slug,
            Model model) {

        CausePage cause = causes.get(slug);

        if (cause == null) {
            return "redirect:/";
        }

        model.addAttribute("cause", cause);

        model.addAttribute(
                "mediaAssets",
                mediaAssetRepository
                        .findByCauseSlugAndPublishedTrueOrderByCreatedAtDesc(slug)
        );

        return "cause-detail";
    }

    private void addCause(
            String slug,
            String title,
            String tagline,
            String overview,
            List<String> aims,
            String impact,
            String contributionMessage,
            String closingMessage) {

        causes.put(
                slug,
                new CausePage(
                        slug,
                        title,
                        tagline,
                        overview,
                        aims,
                        impact,
                        contributionMessage,
                        closingMessage
                )
        );
    }

    public record CausePage(
            String slug,
            String title,
            String tagline,
            String overview,
            List<String> aims,
            String impact,
            String contributionMessage,
            String closingMessage) {
    }
}
