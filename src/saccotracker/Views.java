package saccotracker;

import static saccotracker.Util.esc;
import static saccotracker.Util.money;

import java.util.List;
import java.util.Map;

/**
 * Builds every web page as HTML (Bootstrap 5 handles the responsive layout).
 * This class replaces the old Swing JFrame / JPanel screens.
 */
public final class Views {

    private Views() { }

    /** A one-time message shown at the top of the next page. */
    public record Flash(String type, String text) { }

    // =====================================================================
    // layout shared by every page
    // =====================================================================
    private static String layout(String title, User user, Flash flash, String body) {
        StringBuilder h = new StringBuilder(8192);
        h.append("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
         .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
         .append("<title>").append(esc(title)).append(" · SACCO Tracker</title>")
         .append("<link href=\"https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css\" rel=\"stylesheet\">")
         .append("<style>")
         .append(":root{--sacco:#0B6E4F;--sacco-dark:#084C37;--gold:#F2B705;}")
         .append("body{background:#F3F6F5;color:#1F2933;}")
         .append(".navbar{background:var(--sacco);} .navbar-brand{font-weight:700;letter-spacing:.3px;}")
         .append(".btn-sacco{background:var(--sacco);border-color:var(--sacco);color:#fff;}")
         .append(".btn-sacco:hover{background:var(--sacco-dark);border-color:var(--sacco-dark);color:#fff;}")
         .append(".btn-gold{background:var(--gold);border-color:var(--gold);color:#1F2933;font-weight:600;}")
         .append(".stat{border:0;border-left:6px solid var(--sacco);box-shadow:0 1px 3px rgba(0,0,0,.08);}")
         .append(".stat .label{font-size:.72rem;letter-spacing:.8px;color:#6B7780;font-weight:600;}")
         .append(".stat .value{font-size:1.35rem;font-weight:700;}")
         .append(".nav-pills .nav-link{color:var(--sacco);} .nav-pills .nav-link.active{background:var(--sacco);}")
         .append(".nav-tabs .nav-link{color:var(--sacco);} .nav-tabs .nav-link.active{color:#1F2933;font-weight:600;}")
         .append(".table thead th{background:var(--sacco);color:#fff;white-space:nowrap;border:0;}")
         .append(".table td{white-space:nowrap;} .form-label{font-size:.75rem;font-weight:600;letter-spacing:.6px;color:#6B7780;}")
         .append(".card{border:0;box-shadow:0 1px 3px rgba(0,0,0,.08);}")
         .append("pre.info{background:#F0F7F4;border-radius:.4rem;padding:.8rem 1rem;margin:0;white-space:pre-wrap;}")
         .append("</style></head><body>");

        h.append("<nav class=\"navbar navbar-dark navbar-expand-md\"><div class=\"container\">")
         .append("<a class=\"navbar-brand\" href=\"/\">SACCO Tracker</a>")
         .append("<button class=\"navbar-toggler\" type=\"button\" data-bs-toggle=\"collapse\" data-bs-target=\"#nav\" ")
         .append("aria-controls=\"nav\" aria-expanded=\"false\" aria-label=\"Toggle menu\"><span class=\"navbar-toggler-icon\"></span></button>")
         .append("<div class=\"collapse navbar-collapse\" id=\"nav\">");
        if (user != null) {
            h.append("<span class=\"navbar-text text-white ms-md-auto me-md-3 py-2\">")
             .append(esc(user.getName())).append(" &middot; ").append(esc(user.getUserId())).append("</span>")
             .append("<form method=\"post\" action=\"/logout\" class=\"d-flex\">")
             .append("<button class=\"btn btn-gold btn-sm\" type=\"submit\">Logout</button></form>");
        } else {
            h.append("<span class=\"navbar-text text-white-50 ms-md-auto\">Village Savings &amp; Loan Association</span>");
        }
        h.append("</div></div></nav><main class=\"container py-4\">");
        if (flash != null) {
            h.append("<div class=\"alert alert-").append(esc(flash.type())).append(" alert-dismissible fade show\" role=\"alert\">")
             .append(esc(flash.text()).replace("\n", "<br>"))
             .append("<button type=\"button\" class=\"btn-close\" data-bs-dismiss=\"alert\" aria-label=\"Close\"></button></div>");
        }
        h.append(body)
         .append("</main><footer class=\"text-center text-muted small pb-4\">Your records are private: members see only their own balances.</footer>")
         .append("<script src=\"https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js\"></script>")
         .append("</body></html>");
        return h.toString();
    }

    private static String stat(String label, String value, String colour) {
        return "<div class=\"col\"><div class=\"card stat h-100\" style=\"border-left-color:" + colour + "\">"
                + "<div class=\"card-body py-3\"><div class=\"label\">" + esc(label) + "</div>"
                + "<div class=\"value\">" + esc(value) + "</div></div></div></div>";
    }

    private static String tabs(String base, String active, String[][] items) {
        StringBuilder h = new StringBuilder("<ul class=\"nav nav-pills flex-nowrap overflow-auto mb-3 pb-1\">");
        for (String[] it : items) {
            h.append("<li class=\"nav-item\"><a class=\"nav-link text-nowrap")
             .append(it[0].equals(active) ? " active" : "").append("\" href=\"").append(base).append("?tab=")
             .append(it[0]).append("\">").append(esc(it[1])).append("</a></li>");
        }
        return h.append("</ul>").toString();
    }

    private static String field(String label, String name, String type, String value, String extra) {
        return "<div class=\"mb-3\"><label class=\"form-label\" for=\"" + name + "\">" + esc(label) + "</label>"
                + "<input class=\"form-control\" id=\"" + name + "\" name=\"" + name + "\" type=\"" + type
                + "\" value=\"" + esc(value) + "\" " + extra + "></div>";
    }

    /** A telephone input with a phone icon, a mobile number keypad and a format hint. */
    private static String phoneField(String label, String name, String value, boolean required) {
        return "<div class=\"mb-3\"><label class=\"form-label\" for=\"" + name + "\">" + esc(label) + "</label>"
                + "<div class=\"input-group\"><span class=\"input-group-text\">&#9742; +256</span>"
                + "<input class=\"form-control\" id=\"" + name + "\" name=\"" + name + "\" type=\"tel\" inputmode=\"tel\" "
                + "placeholder=\"0772 123 456\" maxlength=\"20\" autocomplete=\"tel\" value=\"" + esc(value) + "\""
                + (required ? " required" : "") + "></div>"
                + "<div class=\"form-text\">Uganda: 0772123456. Other country: start with + and the country code.</div></div>";
    }

    /** A phone number as tap-to-call link plus a WhatsApp button (phones open the dialler / WhatsApp). */
    static String contactLinks(String phone) {
        String n = Util.normalizePhone(phone);
        if (n == null) {
            return phone == null || phone.isBlank() || phone.equals("-") ? "-" : esc(phone);
        }
        return "<a href=\"tel:" + n + "\" class=\"text-decoration-none\">" + esc(n) + "</a> "
                + "<a class=\"badge bg-success text-decoration-none\" target=\"_blank\" rel=\"noopener\" href=\"https://wa.me/"
                + n.substring(1) + "\">WhatsApp</a>";
    }

    /** "My Profile" tab: shows and edits the signed-in person's contact details. */
    private static void profileTab(StringBuilder b, User u, String action) {
        boolean member = u instanceof Member;
        Member m = member ? (Member) u : null;
        b.append("<div class=\"row g-3\"><div class=\"col-12 col-lg-7\"><div class=\"card\"><div class=\"card-body p-4\">")
         .append("<h2 class=\"h5\">My Contact Details</h2><p class=\"text-muted small\">User ID: <b>").append(esc(u.getUserId()))
         .append("</b> &middot; ").append(esc(u.getName())).append("</p>")
         .append(post(action,
                 phoneField("Phone number", "phone", u.getPhoneContact(), true)
                 + phoneField("Alternative phone (optional)", "altPhone", u.getAlternativePhone(), false)
                 + field("Email (optional)", "email", "email", "-".equals(u.getEmail()) ? "" : u.getEmail(), "maxlength=\"120\"")
                 + (member ? field("Home village / address (optional)", "address", "text", m.getAddress(), "maxlength=\"120\"")
                     + field("Next of kin name", "kinName", "text", m.getNextOfKinName(), "maxlength=\"80\"")
                     + phoneField("Next of kin phone", "kinPhone", m.getNextOfKinPhone(), false) : "")
                 + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Save Changes</button>", ""))
         .append("</div></div></div>");
        if (member) {
            b.append("<div class=\"col-12 col-lg-5\"><div class=\"card\"><div class=\"card-body p-4\"><h2 class=\"h5\">Contact the Treasurer</h2>")
             .append("<p class=\"text-muted small\">Call or message for contributions, loans or any question.</p><ul class=\"list-unstyled mb-0\">");
            for (Treasurer t : DataStore.get().getTreasurers()) {
                b.append("<li class=\"mb-2\"><b>").append(esc(t.getName())).append("</b><br>").append(contactLinks(t.getPhoneContact()));
                if (!t.getAlternativePhone().isEmpty()) {
                    b.append("<br>").append(contactLinks(t.getAlternativePhone()));
                }
                b.append("</li>");
            }
            b.append("</ul></div></div></div>");
        }
        b.append("</div>");
    }

    private static String post(String action, String inner, String attrs) {
        return "<form method=\"post\" action=\"" + action + "\" " + attrs + ">" + inner + "</form>";
    }

    // =====================================================================
    // login / create account
    // =====================================================================
    public static String loginPage(Flash flash, String activeTab, Map<String, String> v) {
        boolean reg = "register".equals(activeTab);
        String type = v.getOrDefault("type", "Member");
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"text-center mb-4\"><h1 class=\"h3 fw-bold\" style=\"color:var(--sacco)\">SACCO Member &amp; Loan Tracker</h1>")
         .append("<div class=\"text-muted\">Village Savings &amp; Loan Association &middot; Bishop Stuart University</div></div>")
         .append("<div class=\"row justify-content-center\"><div class=\"col-12 col-md-8 col-lg-6\"><div class=\"card\"><div class=\"card-body p-4\">")
         .append("<h2 class=\"h5 mb-3\">Welcome</h2>")
         .append("<ul class=\"nav nav-tabs mb-3\" role=\"tablist\">")
         .append("<li class=\"nav-item\"><button class=\"nav-link").append(reg ? "" : " active")
         .append("\" data-bs-toggle=\"tab\" data-bs-target=\"#pane-login\" type=\"button\">Login</button></li>")
         .append("<li class=\"nav-item\"><button class=\"nav-link").append(reg ? " active" : "")
         .append("\" data-bs-toggle=\"tab\" data-bs-target=\"#pane-register\" type=\"button\">Create Account</button></li></ul>")
         .append("<div class=\"tab-content\">");

        b.append("<div class=\"tab-pane fade").append(reg ? "" : " show active").append("\" id=\"pane-login\">")
         .append(post("/login",
                 field("User ID", "userId", "text", v.getOrDefault("userId", ""), "required autocomplete=\"username\" autocapitalize=\"characters\"")
                 + field("Password", "password", "password", "", "required autocomplete=\"current-password\"")
                 + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Login</button>"
                 + "<div class=\"form-text mt-3\">First time? Treasurer demo login: <b>T001</b> / <b>treasurer123</b></div>", ""))
         .append("</div>");

        b.append("<div class=\"tab-pane fade").append(reg ? " show active" : "").append("\" id=\"pane-register\">")
         .append(post("/register",
                 "<div class=\"mb-3\"><label class=\"form-label\" for=\"type\">I am registering as</label>"
                 + "<select class=\"form-select\" id=\"type\" name=\"type\" onchange=\"toggleType(this.value)\">"
                 + "<option" + ("Member".equals(type) ? " selected" : "") + ">Member</option>"
                 + "<option" + ("Treasurer".equals(type) ? " selected" : "") + ">Treasurer</option></select></div>"
                 + "<h3 class=\"h6 text-muted border-bottom pb-1 mb-3\">Personal details</h3>"
                 + field("Full name", "name", "text", v.getOrDefault("name", ""), "required maxlength=\"80\" autocomplete=\"name\"")
                 + field("Email (optional)", "email", "email", v.getOrDefault("email", ""), "maxlength=\"120\" autocomplete=\"email\"")
                 + "<h3 class=\"h6 text-muted border-bottom pb-1 mb-3 mt-4\">Telephone (so the SACCO can reach you)</h3>"
                 + phoneField("Phone number", "phone", v.getOrDefault("phone", ""), true)
                 + phoneField("Alternative phone (optional)", "altPhone", v.getOrDefault("altPhone", ""), false)
                 + "<div id=\"memberBox\" class=\"" + ("Treasurer".equals(type) ? "d-none" : "") + "\">"
                 + field("Home village / address (optional)", "address", "text", v.getOrDefault("address", ""), "maxlength=\"120\"")
                 + "<h3 class=\"h6 text-muted border-bottom pb-1 mb-3 mt-4\">Next of kin (optional)</h3>"
                 + field("Next of kin name", "kinName", "text", v.getOrDefault("kinName", ""), "maxlength=\"80\"")
                 + phoneField("Next of kin phone", "kinPhone", v.getOrDefault("kinPhone", ""), false) + "</div>"
                 + "<div id=\"codeBox\" class=\"" + ("Treasurer".equals(type) ? "" : "d-none") + "\">"
                 + "<h3 class=\"h6 text-muted border-bottom pb-1 mb-3 mt-4\">Treasurer authorisation</h3>"
                 + field("Treasurer authorisation code", "code", "password", "", "autocomplete=\"off\"") + "</div>"
                 + "<h3 class=\"h6 text-muted border-bottom pb-1 mb-3 mt-4\">Password</h3>"
                 + field("Password (min 6 characters)", "regPassword", "password", "", "required minlength=\"6\" autocomplete=\"new-password\"")
                 + field("Confirm password", "confirm", "password", "", "required minlength=\"6\" autocomplete=\"new-password\"")
                 + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Create Account</button>"
                 + "<script>function toggleType(t){var tr=t==='Treasurer';document.getElementById('codeBox').classList.toggle('d-none',!tr);"
                 + "document.getElementById('memberBox').classList.toggle('d-none',tr);}</script>", ""))
         .append("</div></div></div></div></div></div>");
        return layout("Login", null, flash, b.toString());
    }

    // =====================================================================
    // member dashboard
    // =====================================================================
    public static String memberPage(Member m, String tab, Flash flash) {
        DataStore store = DataStore.get();
        String id = m.getUserId();
        double outstanding = store.outstandingFor(id);
        StringBuilder b = new StringBuilder();
        b.append("<h1 class=\"h4 mb-1\">Member Dashboard</h1><p class=\"text-muted\">Welcome back, ")
         .append(esc(m.getName())).append(" &middot; Member ID ").append(esc(id)).append("</p>")
         .append("<div class=\"row row-cols-1 row-cols-sm-3 g-3 mb-4\">")
         .append(stat("SAVINGS BALANCE", money(m.getCurrentContributionAmount()), "#0B6E4F"))
         .append(stat("OUTSTANDING LOAN", money(outstanding), "#F2B705"))
         .append(stat("MEMBERSHIP", m.isMembershipActive() ? "Active" : "Inactive", "#2563EB"))
         .append("</div>")
         .append(tabs("/member", tab, new String[][] {{"savings", "My Savings"}, {"loans", "My Loans"}, {"apply", "Apply for a Loan"}, {"profile", "My Profile"}}));

        if ("loans".equals(tab)) {
            List<Loan> loans = store.loansFor(id);
            b.append("<p>").append(loans.isEmpty() ? "You have no loans. Open \"Apply for a Loan\" to request one."
                    : "Total outstanding: " + esc(money(outstanding))).append("</p>")
             .append("<div class=\"table-responsive card\"><table class=\"table table-striped table-hover mb-0\"><thead><tr>")
             .append("<th>Loan ID</th><th>Status</th><th>Principal</th><th>Interest</th><th>Total Payable</th><th>Balance</th><th>Applied</th><th>Due Date</th></tr></thead><tbody>");
            for (Loan l : loans) {
                b.append("<tr><td>").append(esc(l.getLoanId())).append("</td><td>").append(statusBadge(l.getStatus()))
                 .append("</td><td>").append(esc(money(l.getPrincipalAmount()))).append("</td><td>").append(l.getInterestPercent())
                 .append("%</td><td>").append(esc(money(l.getTotalPayable()))).append("</td><td>")
                 .append(l.isApproved() ? esc(money(l.getBalanceRemaining())) : "-").append("</td><td>")
                 .append(l.getApplicationDate()).append("</td><td>").append(l.getDueDate() == null ? "-" : l.getDueDate().toString())
                 .append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        } else if ("profile".equals(tab)) {
            profileTab(b, m, "/member/profile");
        } else if ("apply".equals(tab)) {
            b.append("<div class=\"card\" style=\"max-width:520px\"><div class=\"card-body p-4\"><h2 class=\"h5\">Loan Application</h2>")
             .append("<p class=\"text-muted small\">Group rules: <b>").append((int) Math.round(Loan.DEFAULT_INTEREST_RATE * 100))
             .append("% interest</b>, repay within <b>").append(Loan.LOAN_PERIOD_DAYS).append(" days</b>, one loan at a time.</p>")
             .append(post("/member/apply",
                     field("Amount requested (UGX)", "amount", "text", "", "required inputmode=\"decimal\" oninput=\"previewLoan(this.value)\"")
                     + "<div id=\"preview\" class=\"text-muted small mb-3\">&nbsp;</div>"
                     + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Submit Loan Request</button>", ""))
             .append("</div></div><script>function previewLoan(v){var n=parseFloat(String(v).replace(/,|UGX/gi,''));")
             .append("var p=document.getElementById('preview');if(!(n>0)){p.innerHTML='&nbsp;';return;}")
             .append("p.textContent='You would repay UGX '+Math.round(n*").append(1 + Loan.DEFAULT_INTEREST_RATE)
             .append(").toLocaleString('en-US')+' in total.';}</script>");
        } else {
            List<Contribution> cs = store.contributionsFor(id);
            b.append("<p>").append(cs.isEmpty() ? "No contributions have been recorded for you yet."
                    : cs.size() + " contribution(s) recorded. Current balance: " + esc(money(m.getCurrentContributionAmount()))).append("</p>")
             .append("<div class=\"table-responsive card\"><table class=\"table table-striped table-hover mb-0\"><thead><tr>")
             .append("<th>Contribution ID</th><th>Date</th><th>Type</th><th>Amount</th></tr></thead><tbody>");
            for (Contribution c : cs) {
                b.append("<tr><td>").append(esc(c.getContributionId())).append("</td><td>").append(c.getContributionDate())
                 .append("</td><td>").append(esc(c.getType())).append("</td><td>").append(esc(money(c.getAmount()))).append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        }
        return layout("Member Dashboard", m, flash, b.toString());
    }

    private static String statusBadge(String status) {
        String cls = switch (status) {
            case "ACTIVE" -> "bg-warning text-dark";
            case "PAID" -> "bg-success";
            case "REJECTED" -> "bg-danger";
            default -> "bg-secondary";
        };
        return "<span class=\"badge " + cls + "\">" + esc(status) + "</span>";
    }

    // =====================================================================
    // treasurer dashboard
    // =====================================================================
    public static String treasurerPage(Treasurer t, String tab, String selectedMember, String searchBy, String q, Flash flash) {
        DataStore store = DataStore.get();
        List<Loan> pending = store.pendingLoans();
        StringBuilder b = new StringBuilder();
        b.append("<h1 class=\"h4 mb-1\">Treasurer Dashboard</h1><p class=\"text-muted\">Welcome back, ")
         .append(esc(t.getName())).append(" &middot; Treasurer ID ").append(esc(t.getUserId())).append("</p>")
         .append("<div class=\"row row-cols-2 row-cols-lg-4 g-3 mb-4\">")
         .append(stat("TOTAL MEMBERS", String.valueOf(store.memberCount()), "#2563EB"))
         .append(stat("GROUP SAVINGS", money(store.totalSavings()), "#0B6E4F"))
         .append(stat("LOANS OUTSTANDING", money(store.totalOutstanding()), "#F2B705"))
         .append(stat("PENDING REQUESTS", String.valueOf(pending.size()), "#C0392B"))
         .append("</div>")
         .append(tabs("/treasurer", tab, new String[][] {{"contrib", "Record Contribution"}, {"requests", "Loan Requests"},
             {"repay", "Loan Repayment"}, {"search", "Search Members"}, {"profile", "My Profile"}}));

        switch (tab) {
            case "requests" -> requestsTab(b, t, pending);
            case "repay" -> repayTab(b, store, selectedMember);
            case "search" -> searchTab(b, t, searchBy, q);
            case "profile" -> profileTab(b, t, "/treasurer/profile");
            default -> contribTab(b, store, selectedMember);
        }
        return layout("Treasurer Dashboard", t, flash, b.toString());
    }

    private static String memberSelect(DataStore store, String tab, String selectedId) {
        StringBuilder s = new StringBuilder("<form method=\"get\" action=\"/treasurer\" class=\"mb-3\">")
                .append("<input type=\"hidden\" name=\"tab\" value=\"").append(tab).append("\">")
                .append("<label class=\"form-label\" for=\"m\">Member</label>")
                .append("<select class=\"form-select\" id=\"m\" name=\"m\" onchange=\"this.form.submit()\">");
        for (Member m : store.getMembers()) {
            s.append("<option value=\"").append(esc(m.getUserId())).append("\"")
             .append(m.getUserId().equalsIgnoreCase(selectedId) ? " selected" : "").append(">")
             .append(esc(m.getUserId() + " – " + m.getName())).append("</option>");
        }
        return s.append("</select><noscript><button class=\"btn btn-outline-secondary btn-sm mt-2\">Select</button></noscript></form>").toString();
    }

    private static Member pick(DataStore store, String selectedId) {
        Member m = selectedId == null ? null : store.findMemberById(selectedId);
        if (m == null) {
            List<Member> all = store.getMembers();
            m = all.isEmpty() ? null : all.get(0);
        }
        return m;
    }

    private static void contribTab(StringBuilder b, DataStore store, String selectedId) {
        Member m = pick(store, selectedId);
        b.append("<div class=\"card\" style=\"max-width:520px\"><div class=\"card-body p-4\"><h2 class=\"h5\">Record Member Contribution</h2>");
        if (m == null) {
            b.append("<p class=\"text-muted mb-0\">No members have registered yet.</p></div></div>");
            return;
        }
        b.append(memberSelect(store, "contrib", m.getUserId()))
         .append("<p class=\"text-muted small\">Current savings: ").append(esc(money(m.getCurrentContributionAmount())))
         .append("<br>Phone: ").append(contactLinks(m.getPhoneContact())).append("</p>")
         .append(post("/treasurer/contribute",
                 "<input type=\"hidden\" name=\"member\" value=\"" + esc(m.getUserId()) + "\">"
                 + field("Contribution amount (UGX)", "amount", "text", "", "required inputmode=\"decimal\"")
                 + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Record Contribution</button>", ""))
         .append("</div></div>");
    }

    private static void requestsTab(StringBuilder b, Treasurer t, List<Loan> pending) {
        DataStore store = DataStore.get();
        b.append("<p class=\"text-muted\">Approve (issue) or reject each request below.</p>")
         .append("<div class=\"table-responsive card\"><table class=\"table table-striped align-middle mb-0\"><thead><tr>")
         .append("<th>Loan ID</th><th>Member</th><th>Phone</th><th>Amount Requested</th><th>Member Savings</th><th>3x Savings Guideline</th><th>Applied</th><th>Action</th></tr></thead><tbody>");
        if (pending.isEmpty()) {
            b.append("<tr><td colspan=\"8\" class=\"text-center text-muted py-4\">No pending loan requests.</td></tr>");
        }
        for (Loan l : pending) {
            Member m = store.findMemberById(l.getMemberId());
            double limit = t.loanGuidelineFor(m);
            boolean over = l.getPrincipalAmount() > limit;
            String warn = over ? "return confirm('" + esc(m.getName().replaceAll("[^\\p{L}\\p{N} .-]", "")) + " is asking for "
                    + money(l.getPrincipalAmount()) + ", which is more than " + Treasurer.LOAN_TO_SAVINGS_MULTIPLE
                    + "x their savings (" + money(limit) + "). Approve anyway?')" : "return confirm('Approve loan " + l.getLoanId() + "?')";
            b.append("<tr><td>").append(esc(l.getLoanId())).append("</td><td>").append(esc(m.getName() + " (" + m.getUserId() + ")"))
             .append("</td><td>").append(contactLinks(m.getPhoneContact()))
             .append("</td><td>").append(esc(money(l.getPrincipalAmount()))).append(over ? " <span class=\"badge bg-danger\">above guideline</span>" : "")
             .append("</td><td>").append(esc(money(m.getCurrentContributionAmount()))).append("</td><td>").append(esc(money(limit)))
             .append("</td><td>").append(l.getApplicationDate()).append("</td><td><div class=\"d-flex gap-2\">")
             .append(post("/treasurer/approve", "<input type=\"hidden\" name=\"loan\" value=\"" + esc(l.getLoanId())
                     + "\"><button class=\"btn btn-sacco btn-sm\">Approve</button>", "onsubmit=\"" + warn + "\""))
             .append(post("/treasurer/reject", "<input type=\"hidden\" name=\"loan\" value=\"" + esc(l.getLoanId())
                     + "\"><button class=\"btn btn-danger btn-sm\">Reject</button>",
                     "onsubmit=\"return confirm('Reject loan request " + l.getLoanId() + "?')\""))
             .append("</div></td></tr>");
        }
        b.append("</tbody></table></div>");
    }

    private static void repayTab(StringBuilder b, DataStore store, String selectedId) {
        Member m = pick(store, selectedId);
        b.append("<div class=\"card\" style=\"max-width:520px\"><div class=\"card-body p-4\"><h2 class=\"h5\">Record Loan Repayment</h2>");
        if (m == null) {
            b.append("<p class=\"text-muted mb-0\">No members have registered yet.</p></div></div>");
            return;
        }
        Loan l = store.activeLoanFor(m.getUserId());
        b.append(memberSelect(store, "repay", m.getUserId()))
         .append("<p class=\"text-muted small\">Phone: ").append(contactLinks(m.getPhoneContact())).append("</p>");
        if (l == null) {
            b.append("<pre class=\"info mb-0\">").append(esc(m.getName() + " has no active loan.")).append("</pre>");
        } else {
            b.append("<pre class=\"info mb-3\">")
             .append(esc("Loan ID:            " + l.getLoanId() + "\n"
                     + "Principal:          " + money(l.getPrincipalAmount()) + "\n"
                     + "Interest:           " + l.getInterestPercent() + "%\n"
                     + "Total payable:      " + money(l.getTotalPayable()) + "\n"
                     + "Balance remaining:  " + money(l.getBalanceRemaining()) + "\n"
                     + "Due date:           " + l.getDueDate()))
             .append("</pre>")
             .append(post("/treasurer/repay",
                     "<input type=\"hidden\" name=\"member\" value=\"" + esc(m.getUserId()) + "\">"
                     + field("Repayment amount (UGX)", "amount", "text", "", "required inputmode=\"decimal\"")
                     + "<button class=\"btn btn-sacco w-100\" type=\"submit\">Record Repayment</button>", ""));
        }
        b.append("</div></div>");
    }

    private static void searchTab(StringBuilder b, Treasurer t, String by, String q) {
        boolean byId = "id".equals(by);
        boolean byPhone = "phone".equals(by);
        List<Member> results = new java.util.ArrayList<>();
        String note;
        if (byPhone) {
            String want = q.replaceAll("[^0-9]", "");
            String wantNo0 = want.startsWith("0") ? want.substring(1) : want;
            for (Member m : DataStore.get().getMembers()) {
                String have = String.valueOf(Util.normalizePhone(m.getPhoneContact())).replaceAll("[^0-9]", "");
                String alt = String.valueOf(Util.normalizePhone(m.getAlternativePhone())).replaceAll("[^0-9]", "");
                if (!wantNo0.isEmpty() && (have.contains(wantNo0) || alt.contains(wantNo0))) {
                    results.add(m);
                }
            }
            note = want.isEmpty() ? "Type part of a phone number, e.g. 772123." : results.size() + " member(s) found.";
        } else if (byId) {
            String digits = q.toUpperCase().replace("M", "").trim();
            try {
                Member m = t.searchMember(Integer.parseInt(digits));      // overload #2: int id
                if (m != null) {
                    results.add(m);
                }
                note = results.size() + " member(s) found.";
            } catch (NumberFormatException ex) {
                note = q.isEmpty() ? "Enter the member number, e.g. 204 or M204." : "Enter the member number, e.g. 204 or M204.";
            }
        } else {
            results = t.searchMember(q);                                   // overload #1: String name
            note = q.isEmpty() ? results.size() + " member(s). Type a name and press Search to filter."
                    : results.size() + " member(s) found.";
        }
        b.append("<form method=\"get\" action=\"/treasurer\" class=\"row g-2 mb-2\"><input type=\"hidden\" name=\"tab\" value=\"search\">")
         .append("<div class=\"col-12 col-sm-auto\"><select class=\"form-select\" name=\"by\">")
         .append("<option value=\"name\"").append(byId ? "" : " selected").append(">By name</option>")
         .append("<option value=\"id\"").append(byId ? " selected" : "").append(">By member ID</option>")
         .append("<option value=\"phone\"").append(byPhone ? " selected" : "").append(">By phone</option></select></div>")
         .append("<div class=\"col\"><input class=\"form-control\" name=\"q\" value=\"").append(esc(q))
         .append("\" placeholder=\"Name or member ID\"></div>")
         .append("<div class=\"col-12 col-sm-auto\"><button class=\"btn btn-sacco w-100\">Search</button></div></form>")
         .append("<p class=\"text-muted small\">").append(esc(note)).append("</p>")
         .append("<div class=\"table-responsive card\"><table class=\"table table-striped table-hover mb-0\"><thead><tr>")
         .append("<th>Member ID</th><th>Name</th><th>Phone</th><th>Alternative Phone</th><th>Next of Kin</th><th>Savings</th><th>Loan Owed</th><th>Membership</th></tr></thead><tbody>");
        DataStore store = DataStore.get();
        for (Member m : results) {
            b.append("<tr><td>").append(esc(m.getUserId())).append("</td><td>").append(esc(m.getName())).append("</td><td>")
             .append(contactLinks(m.getPhoneContact())).append("</td><td>")
             .append(m.getAlternativePhone().isEmpty() ? "-" : contactLinks(m.getAlternativePhone())).append("</td><td>")
             .append(m.getNextOfKinName().isEmpty() ? "-" : esc(m.getNextOfKinName()) + (m.getNextOfKinPhone().isEmpty() ? "" : " " + contactLinks(m.getNextOfKinPhone())))
             .append("</td><td>").append(esc(money(m.getCurrentContributionAmount())))
             .append("</td><td>").append(esc(money(store.outstandingFor(m.getUserId())))).append("</td><td>")
             .append(m.isMembershipActive() ? "Active" : "Inactive").append("</td></tr>");
        }
        b.append("</tbody></table></div>");
    }

    public static String notFound() {
        return layout("Not found", null, null, "<div class=\"text-center py-5\"><h1>404</h1><p>Page not found.</p><a class=\"btn btn-sacco\" href=\"/\">Back to home</a></div>");
    }
}
