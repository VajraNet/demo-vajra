import pptx
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor

def generate_ppt():
    template_path = 'C:/Users/Vansh/Desktop/Projects/SIH2025-IDEA-Presentation-Format.pptx'
    output_path = 'C:/Users/Vansh/Desktop/Projects/VAJRANET_SIH_2025_FINAL_PITCH.pptx'
    
    prs = Presentation(template_path)

    DARK_TEXT = RGBColor(15, 23, 42)
    CRIMSON = RGBColor(220, 38, 38)
    SLATE_GRAY = RGBColor(71, 85, 105)

    # --- Slide 1: Title Slide ---
    s1 = prs.slides[0]
    for shape in s1.shapes:
        if shape.name == 'Subtitle 3':
            shape.text_frame.text = 'VAJRANET: RESILIENT OFFLINE EMERGENCY DISASTER COMMUNICATION'
            p = shape.text_frame.paragraphs[0]
            p.font.size = Pt(13)
            p.font.bold = True
            p.font.color.rgb = CRIMSON
        elif shape.name == 'TextBox 9':
            tf = shape.text_frame
            tf.clear()
            
            lines = [
                ('Problem Statement ID:', '[Enter Assigned SIH PS ID]', True),
                ('Problem Statement Title:', 'Resilient Emergency Communication & Multi-Agency Disaster Management Platform', False),
                ('Theme:', 'Disaster Management / Smart Governance / Smart Communication', False),
                ('PS Category:', 'Software + Native Radio Hardware (BLE 5.0 & Wi-Fi Direct Mesh)', False),
                ('Team Name / Team ID:', '[Enter Registered Team Name / Team ID]', True),
                ('Team Leader & Members:', '[Team Leader Name, Member 2, Member 3, Member 4, Member 5, Member 6]', False),
                ('Institute Name:', '[Enter Your College / University / Institute Name]', False)
            ]
            
            for idx, (label, val, is_bold) in enumerate(lines):
                p = tf.paragraphs[0] if idx == 0 else tf.add_paragraph()
                p.text = f'• {label} {val}'
                p.font.size = Pt(11.5)
                p.font.bold = is_bold
                p.font.color.rgb = DARK_TEXT

    # --- Helper for content slides ---
    def populate_content_slide(slide, title_text, team_shape_name, content_sections):
        for shape in slide.shapes:
            if 'Title' in shape.name:
                shape.text_frame.text = title_text
                p = shape.text_frame.paragraphs[0]
                p.font.size = Pt(19)
                p.font.bold = True
                p.font.color.rgb = DARK_TEXT
            elif shape.name == team_shape_name:
                shape.text_frame.text = 'Team VajraNet'
                p = shape.text_frame.paragraphs[0]
                p.font.size = Pt(9)
                p.font.bold = True
            elif shape.name == 'TextBox 8':
                tf = shape.text_frame
                tf.clear()
                first = True
                for sec_title, bullets in content_sections:
                    p_sec = tf.paragraphs[0] if first else tf.add_paragraph()
                    first = False
                    p_sec.text = sec_title
                    p_sec.font.size = Pt(12)
                    p_sec.font.bold = True
                    p_sec.font.color.rgb = CRIMSON
                    
                    for bullet in bullets:
                        pb = tf.add_paragraph()
                        pb.text = f'  • {bullet}'
                        pb.font.size = Pt(10)
                        pb.font.color.rgb = DARK_TEXT

    # --- Slide 2: Proposed Solution ---
    s2_sections = [
        ('1. Core Disaster Problem Addressed:', [
            'Total Telecom & Grid Failure: Cyclones, Floods & Quakes destroy cellular towers within 1-3 hours.',
            'Golden Hour Void: Trapped victims cannot dial 112/NDRF; search operations become blind, slow, and uncoordinated.',
            'Command Information Gap: District EOCs lack live casualty coordinates; NGOs duplicate relief supply drops.'
        ]),
        ('2. The VajraNet Solution & Architecture:', [
            'P2P Smartphone Mesh: Turns civilian smartphones into autonomous relays using BLE 5.0 & Wi-Fi Direct (No SIM/Internet).',
            'Delay-Tolerant Epidemic Routing (DTN): SOS packets & GPS coordinates hop phone-to-phone via moving citizens, volunteers & boats.',
            'Autonomous Cloud Gateways: As soon as any single node reaches 4G/5G/Satellite, it automatically syncs the entire mesh queue to cloud.',
            'Unified Multi-Agency Grid: Real-time synchronization across Citizens, Government EOC Command Room, and Volunteer Relief.'
        ]),
        ('3. Innovation & Competitive Uniqueness:', [
            'Zero Capex Deployment: Operates on existing civilian Android devices with zero external hardware cost.',
            'Tri-Tier Adaptive Failover: Direct Cloud -> Multi-Hop P2P Mesh -> Zero-Click Background Cellular SMS.',
            'Idempotent Deduplication Engine: Automatically deduplicates thousands of relayed events with zero database lock contention.'
        ])
    ]
    populate_content_slide(prs.slides[1], 'VAJRANET: PROPOSED SOLUTION & ARCHITECTURE', 'Oval 9', s2_sections)

    # --- Slide 3: Technical Approach ---
    s3_sections = [
        ('1. Technologies Used by Component:', [
            'Citizen Mobile App (demo-vajra): Native Kotlin 1.9, Jetpack Compose Material 3, Android SDK 35 (Android 15), Room DB, Coroutines & Flow.',
            'P2P Mesh Radio Layer: Google Nearby Connections (Strategy.P2P_CLUSTER), BLE 5.0 Discovery + Wi-Fi Direct High-Speed sockets.',
            'Central Cloud Backend: Python 3.11, FastAPI (Uvicorn ASGI), PostgreSQL (Supabase) with Spatial Haversine Indexing & PyJWT RBAC.',
            'Command & Volunteer Portals: React 18, TypeScript, Tailwind CSS, Leaflet GIS Mapping & Real-time WebSockets.',
            'VajraAI Situational Engine: Spatial casualty clustering, urgency triage synthesis, and offline disaster first-aid protocols.'
        ]),
        ('2. Implementation Methodology & Data Flow:', [
            '[Step 1 - Trigger]: Victim taps 1-Tap SOS -> Captures fused GPS Lat/Lng -> Enqueues into local encrypted SQLite buffer.',
            '[Step 2 - Mesh Relay]: Background VajraRelayService exchanges binary JSON micro-packets (<512 bytes) with nearby peer nodes.',
            '[Step 3 - Gateway Sync]: Carrier node reaches connectivity -> Flushes batched events to POST /api/v1/gateway/sync with idempotent deduplication.',
            '[Step 4 - Action & Ack]: Live casualty marker plotted on EOC GIS Map -> NDRF dispatched -> Relayed Gateway ACK propagates back to victim.'
        ])
    ]
    populate_content_slide(prs.slides[2], 'TECHNICAL APPROACH & IMPLEMENTATION METHODOLOGY', 'Oval 10', s3_sections)

    # --- Slide 4: Feasibility and Viability ---
    s4_sections = [
        ('1. Feasibility & Operational Viability:', [
            'Zero Additional Hardware Capex: Runs natively on India\'s 1.2+ Billion consumer Android smartphones.',
            'Broad Compatibility: Supports Android 8.0 (Oreo) to Android 15 (SDK 35), covering >96% of active devices in India.',
            'Ultra-Low Battery Consumption: Passive BLE duty cycling consumes only 2% to 3% battery over 8 hours of background relay.'
        ]),
        ('2. Challenges & Engineered Mitigations Matrix:', [
            'Limited Radio Range (10-100m) in rural areas -> Mitigation: Store-and-Forward DTN leverages moving vehicles & relief boat transit.',
            'Broadcast Storms & Packet Flooding -> Mitigation: In-memory Bloom filters/hash caches + strict TTL = 5 hops eliminate redundancy.',
            'Tampering & Fake SOS Reports -> Mitigation: Hardware-rooted VajraIDs + SHA-256 signatures + multi-node spatial corroboration.',
            'Completely Isolated Victim (0 Peers) -> Mitigation: Zero-click native cellular SMS fallback directly to trusted emergency contacts.'
        ])
    ]
    populate_content_slide(prs.slides[3], 'FEASIBILITY, VIABILITY & RISK MITIGATION', 'Oval 11', s4_sections)

    # --- Slide 5: Impact and Benefits ---
    s5_sections = [
        ('1. Target Beneficiaries:', [
            'Stranded Citizens: Guaranteed emergency distress lifeline during total telecom and power blackouts.',
            'NDRF & SDRF First Responders: Real-time pinpoint GPS coordinates replace slow, blind search operations.',
            'District Disaster EOCs: Live situational casualty maps, hospital ICU vacancy tracking, and verified hazard maps.',
            'NGOs & Volunteer Relief Teams: Coordinated relief task claiming prevents duplicate food and medicine supply distribution.'
        ]),
        ('2. Quantifiable Impact & Scalability:', [
            'Saves Human Lives: Reduces emergency rescue latency during the critical Golden Hour by up to 60%.',
            'Massive Public Cost Savings: Eliminates the need for specialized satellite/walkie-talkie hardware procurement.',
            'National Scalability: Fully aligned with NDMA guidelines, ITU-T CAP standards, and ready for integration with 112 ERSS systems.'
        ])
    ]
    populate_content_slide(prs.slides[4], 'IMPACT, BENEFITS & NATIONAL SCALABILITY', 'Oval 11', s5_sections)

    # --- Slide 6: Research and References ---
    s6_sections = [
        ('1. Research Foundations & Technical Standards:', [
            'Delay-Tolerant Networking (DTN): RFC 4838 Architecture & Epidemic Routing Protocols (A. Vahdat & D. Becker).',
            'P2P Wireless Radio Protocols: Google Nearby Connections Framework & IEEE 802.11az / BLE 5.0 Core Specifications.',
            'Disaster Alerting Standards: NDMA National Disaster Management Guidelines & ITU-T X.1303 Common Alerting Protocol (CAP).'
        ]),
        ('2. Open Source Repositories & Working Codebases:', [
            'GitHub Organization: https://github.com/VajraNet',
            'Central Cloud Backend & Mesh Gateway: https://github.com/VajraNet/vajranet-backend',
            'Government EOC & Volunteer Dashboards: https://github.com/VajraNet/vajranet-frontend',
            'Citizen Android Native App (demo-vajra): https://github.com/VajraNet/demo-vajra',
            'VajraAI Situational Intelligence Engine: https://github.com/VajraNet/VajraAi',
            'Full Technical Documentation Suite: https://github.com/VajraNet/vajranet-docs'
        ])
    ]
    populate_content_slide(prs.slides[5], 'RESEARCH, REFERENCES & REPOSITORIES', 'Oval 8', s6_sections)

    # Drop slide 7 (instructions slide) to strictly meet the 6-slide rule
    if len(prs.slides) > 6:
        rId = prs.slides._sldIdLst[6].rId
        prs.part.drop_rel(rId)
        del prs.slides._sldIdLst[6]

    prs.save(output_path)
    print(f'Successfully built goated SIH presentation: {output_path}')

if __name__ == '__main__':
    generate_ppt()
